import Foundation
import Testing
@testable import YakCore

struct ModelCodingTests {
    private let decoder = YakJSON.makeDecoder()

    @Test("서버 형식의 복용 JSON을 읽는다 [#15 AC-25]")
    func decodesDose() throws {
        let json = """
        {
          "id": "dose-1", "prescriptionId": "rx-1", "petId": "pet-1", "medicationId": "med-1",
          "scheduledAt": "2026-12-04T20:00:00", "amount": 0.5, "status": "GIVEN",
          "recordedBy": "member-1", "recordedAt": "2026-12-04T20:03:00", "givenAt": "2026-12-04T20:00:00",
          "history": [
            { "kind": "SKIPPED", "memberId": "member-2", "recordedAt": "2026-12-04T19:30:00",
              "skipReason": "병원", "canceledAt": "2026-12-04T19:40:00" },
            { "kind": "GIVEN", "memberId": "member-1", "recordedAt": "2026-12-04T20:03:00",
              "givenAt": "2026-12-04T20:00:00" }
          ]
        }
        """

        let dose = try decoder.decode(Dose.self, from: Data(json.utf8))

        let eight = LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(hour: 20, minute: 0))
        #expect(dose.scheduledAt == eight)
        #expect(dose.amount == 0.5)
        #expect(dose.status == .given)
        #expect(dose.recordedBy == "member-1")
        #expect(dose.givenAt == eight)
        #expect(dose.skipReason == nil)
        #expect(dose.history.count == 2)
        #expect(dose.history[0].kind == .skipped)
        #expect(dose.history[0].canceledAt == eight.addingTimeInterval(-20 * 60))
        #expect(dose.activeRecord == dose.history[1])
    }

    @Test("모든 기록이 취소된 복용에는 지금 기록이 없다")
    func activeRecordIgnoresCanceled() {
        let at = LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(hour: 8, minute: 0))
        let canceled = DoseRecord(
            kind: .given,
            memberId: "m",
            recordedAt: at,
            givenAt: nil,
            skipReason: nil,
            canceledAt: at
        )
        let dose = Dose(
            id: "d",
            prescriptionId: "rx",
            petId: "p",
            medicationId: "med",
            scheduledAt: at,
            amount: 1,
            status: .pending,
            recordedBy: nil,
            recordedAt: nil,
            givenAt: nil,
            skipReason: nil,
            history: [canceled]
        )

        #expect(dose.activeRecord == nil)
    }

    @Test("처방의 반복 일정 네 가지를 읽고 같은 JSON으로 쓴다 [#15 AC-25, RX-11]", arguments: [
        (#"{"type":"DAILY"}"#, RepeatRule.daily),
        (#"{"type":"WEEKDAYS","weekdays":["MON","FRI"]}"#, RepeatRule.weekdays([.monday, .friday])),
        (#"{"intervalDays":2,"type":"EVERY_N_DAYS"}"#, RepeatRule.everyNDays(2)),
        (#"{"dayOfMonth":31,"type":"MONTHLY_DAY"}"#, RepeatRule.monthlyDay(31)),
    ])
    func codesRepeatRule(json: String, expected: RepeatRule) throws {
        let rule = try decoder.decode(RepeatRule.self, from: Data(json.utf8))
        let encoded = try String(decoding: YakJSON.makeEncoder().encode(rule), as: UTF8.self)

        #expect(rule == expected)
        #expect(encoded == json)
    }

    @Test("모르는 반복 일정은 읽지 않는다")
    func rejectsUnknownRepeatRule() {
        #expect(throws: DecodingError.self) {
            try decoder.decode(RepeatRule.self, from: Data(#"{"type":"YEARLY"}"#.utf8))
        }
    }

    @Test("서버 형식의 처방 JSON을 읽는다 [#15 AC-25]")
    func decodesPrescription() throws {
        let json = """
        {
          "id": "rx-1", "petId": "pet-1", "medicationId": "med-1",
          "repeat": { "type": "EVERY_N_DAYS", "intervalDays": 2 },
          "times": [ { "time": "19:00", "amount": 3 } ],
          "startDate": "2026-11-04", "endDate": "2026-12-10"
        }
        """

        let prescription = try decoder.decode(Prescription.self, from: Data(json.utf8))

        #expect(prescription.repeat == .everyNDays(2))
        #expect(prescription.times == [DoseTime(time: LocalTime(hour: 19, minute: 0), amount: 3)])
        #expect(prescription.startDate == LocalDate(year: 2026, month: 11, day: 4))
        #expect(prescription.endDate == LocalDate(year: 2026, month: 12, day: 10))
        #expect(prescription.endedAt == nil)
    }

    @Test("약의 단위는 RX-15의 9개다 [RX-15]")
    func doseUnits() {
        // 정, ml, mg, 포, 캡슐, 방울, 개, 스푼, 회
        #expect(DoseUnit.allCases.map(\.rawValue) == [
            "TABLET", "ML", "MG", "PACKET", "CAPSULE", "DROP", "PIECE", "SPOON", "TIMES",
        ])
    }

    @Test("닉네임이 없는 회원은 탈퇴한 회원이다 [MEM-15]")
    func withdrawnMember() {
        #expect(Member(id: "m", nickname: nil, icon: nil).isWithdrawn)
        #expect(!Member(id: "m", nickname: "누나", icon: "flower").isWithdrawn)
    }
}
