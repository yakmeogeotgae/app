import Foundation
import Testing
@testable import YakCore

/// 오류의 글에 투약 기록, 건너뛴 사유, 회원 ID가 나오지 않는다(architecture.md 보안의 기본, #46).
@Suite("오류의 글")
struct ErrorDescriptionTests {
    private let record = DoseRecord(
        kind: .skipped,
        memberId: "member-secret-7",
        recordedAt: LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(hour: 8, minute: 0)),
        givenAt: nil,
        skipReason: "토해서 못 먹였어요",
        canceledAt: nil
    )
    private let waits = [NudgeWait(memberId: "member-secret-9", remainingSeconds: 120)]

    @Test("이미 기록됨 충돌의 글에는 기록의 회원 ID와 사유가 나오지 않는다")
    func conflictHidesRecord() {
        let texts = [
            String(describing: ApiError.conflict(.alreadyRecorded(record))),
            String(describing: AppError.conflict(.alreadyRecorded(record))),
            String(reflecting: ApiError.conflict(.alreadyRecorded(record))),
            "\(AppError.conflict(.alreadyRecorded(record)))",
        ]
        for text in texts {
            #expect(!text.contains("member-secret-7"))
            #expect(!text.contains("토해서"))
        }
        #expect(texts[0] == "ApiError.conflict(alreadyRecorded)")
        #expect(texts[1] == "AppError.conflict(alreadyRecorded)")
    }

    @Test("잔소리 대기의 글에는 회원 ID가 나오지 않고 사람 수만 나온다")
    func cooldownHidesMembers() {
        let api = String(describing: ApiError.nudgeCooldown(waits))
        let app = String(describing: AppError.cooldown(waits))
        #expect(!api.contains("member-secret-9"))
        #expect(!app.contains("member-secret-9"))
        #expect(api == "ApiError.nudgeCooldown(1)")
        #expect(app == "AppError.cooldown(1)")
    }

    @Test("값이 없는 오류의 글은 경우의 이름이다")
    func plainCases() {
        #expect(String(describing: ApiError.notFound) == "ApiError.notFound")
        #expect(String(describing: AppError.offline) == "AppError.offline")
        #expect(String(describing: ApiError.conflict(.stale)) == "ApiError.conflict(stale)")
    }

    @Test("dump나 Mirror로 펼쳐도 기록과 회원 ID가 나오지 않는다")
    func mirrorHidesPayload() {
        var dumped = ""
        dump(ApiError.conflict(.alreadyRecorded(record)), to: &dumped)
        dump(AppError.cooldown(waits), to: &dumped)
        #expect(!dumped.contains("member-secret"))
        #expect(!dumped.contains("토해서"))
        #expect(Mirror(reflecting: ApiError.nudgeCooldown(waits)).children.isEmpty)
    }

    @Test("기록, 복용, 잔소리 대기의 글에도 회원 ID와 사유가 나오지 않는다 [#141]")
    func modelsHidePersonalValues() {
        let dose = Dose(
            id: "dose-1",
            prescriptionId: "rx-1",
            petId: "pet-1",
            medicationId: "med-1",
            scheduledAt: record.recordedAt,
            amount: 1,
            status: .skipped,
            recordedBy: "member-secret-7",
            recordedAt: record.recordedAt,
            givenAt: nil,
            skipReason: "토해서 못 먹였어요",
            history: [record]
        )
        var dumped = ""
        dump(dose, to: &dumped)
        dump(record, to: &dumped)
        dump(waits, to: &dumped)
        let texts = [
            String(describing: record), String(reflecting: record),
            String(describing: dose), String(reflecting: dose),
            String(describing: waits), dumped,
        ]
        for text in texts {
            #expect(!text.contains("member-secret"))
            #expect(!text.contains("토해서"))
        }
    }
}
