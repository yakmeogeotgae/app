import Foundation
import Testing
@testable import YakCore

struct MockApiClientReadTests {
    private typealias ID = MockData.ID
    private let api = MockApiClient(clock: FixedClock(DesignTime.now))

    @Test("지금 회원은 기본으로 가족장 태풍이다 [#15 AC-11]")
    func meIsTaepung() async throws {
        let me = try await api.me()

        #expect(me.nickname == "태풍")
    }

    @Test("가족 콩이네의 가족장은 태풍이고 구성원은 태풍, 누나, 엄마, 아빠다 [#15 AC-11]")
    func family() async throws {
        let families = try await api.families()

        let family = try #require(families.first)
        #expect(families.map(\.name) == ["콩이네", "자취방"])
        #expect(family.name == "콩이네")
        #expect(family.members.compactMap(\.nickname) == ["태풍", "누나", "엄마", "아빠"])
        #expect(family.members.first { $0.id == family.leaderId }?.nickname == "태풍")
        #expect(family.members.map(\.icon) == ["cloud", "sun", "flower", "leaf"])
    }

    @Test("반려동물은 콩이(강아지), 보리(고양이), 별이 된 초코다 [#15 AC-11]")
    func pets() async throws {
        let pets = try await api.pets(familyId: ID.family)

        #expect(pets.map(\.name) == ["콩이", "보리", "초코"])
        #expect(pets.map(\.species) == [.dog, .cat, .dog])
        #expect(pets.map { $0.starredAt != nil } == [false, false, true])
        #expect(pets.map(\.icon) == ["dog1", "cat1", "dog3"])
    }

    @Test("약은 6개이고 아포퀠 5.4mg에만 처방이 없다 [#15 AC-11, D1-MedList]")
    func medicationsAndPrescriptions() async throws {
        let medications = try await api.medications(familyId: ID.family)
        let prescriptions = try await api.prescriptions(familyId: ID.family)

        #expect(medications.map(\.name) == ["심장약", "관절 영양제", "신장 영양제", "눈약", "귀약", "아포퀠 5.4mg"])
        #expect(medications.map(\.unit) == [.tablet, .piece, .ml, .drop, .drop, .tablet])
        let prescribed = Set(prescriptions.map(\.medicationId))
        #expect(medications.filter { !prescribed.contains($0.id) }.map(\.name) == ["아포퀠 5.4mg"])
    }

    @Test("귀약은 보리에게 2일마다 오후 7시 3방울이고 6일 뒤에 끝난다 [#15 AC-11, D1-MedList]")
    func earDropPrescription() async throws {
        let prescriptions = try await api.prescriptions(familyId: ID.family)

        let ear = try #require(prescriptions.first { $0.medicationId == ID.earDrop })
        #expect(ear.petId == ID.bori)
        #expect(ear.repeat == .everyNDays(2))
        #expect(ear.times == [DoseTime(time: LocalTime(hour: 19, minute: 0), amount: 3)])
        #expect(ear.endDate == LocalDate(year: 2026, month: 12, day: 10))
    }

    @Test("먹이는 중인 처방 5개의 약, 반려동물, 반복, 시각과 양이 D1-MedList와 같다 [#15 AC-11, D1-MedList]")
    func allPrescriptions() async throws {
        let prescriptions = try await api.prescriptions(familyId: ID.family)
        func time(_ hour: Int, _ amount: Double) -> DoseTime {
            DoseTime(time: LocalTime(hour: hour, minute: 0), amount: amount)
        }

        let summary = prescriptions
            .filter { $0.endedAt == nil } // 끝난 처방은 D2-MedDetail의 것이다(#25)
            .map { "\($0.medicationId) \($0.petId) \($0.repeat) \($0.times) \($0.endDate.map(\.description) ?? "-")" }

        #expect(summary == [
            "\(ID.heart) \(ID.kongi) \(RepeatRule.daily) \([time(8, 0.5), time(20, 0.5)]) -",
            "\(ID.joint) \(ID.kongi) \(RepeatRule.daily) \([time(13, 1)]) -",
            "\(ID.kidney) \(ID.kongi) \(RepeatRule.daily) \([time(22, 2)]) -",
            "\(ID.eyeDrop) \(ID.bori) \(RepeatRule.daily) \([time(8, 1)]) -",
            "\(ID.earDrop) \(ID.bori) \(RepeatRule.everyNDays(2)) \([time(19, 3)]) 2026-12-10",
        ])
    }

    @Test("시안의 시각에 오늘 복용 6개 중 3개는 먹임, 귀약은 놓침, 나머지는 아직이다 [#15 AC-12, App-2-Home, DOSE-5]")
    func todayDosesAtDesignTime() async throws {
        let doses = try await api.doses(familyId: ID.family, date: DesignTime.day)

        #expect(doses.map(\.scheduledAt) == [
            DesignTime.at(8, 0), DesignTime.at(8, 0), DesignTime.at(13, 0),
            DesignTime.at(19, 0), DesignTime.at(20, 0), DesignTime.at(22, 0),
        ])
        #expect(doses.map(\.medicationId) == [ID.heart, ID.eyeDrop, ID.joint, ID.earDrop, ID.heart, ID.kidney])
        #expect(doses.map(\.status) == [.given, .given, .given, .missed, .pending, .pending])
        #expect(doses.map(\.amount) == [0.5, 1, 1, 3, 0.5, 2])
        #expect(doses[0].recordedBy == ID.mom)
        #expect(doses[0].recordedAt == DesignTime.at(8, 3))
        #expect(doses[2].recordedBy == ID.sister)
    }

    @Test("내일은 매일 처방의 복용만 있고 모레부터는 없다 [#21 AC-25]")
    func otherDayDoses() async throws {
        let tomorrow = try await api.doses(familyId: ID.family, date: DesignTime.day.adding(days: 1))
        let later = try await api.doses(familyId: ID.family, date: DesignTime.day.adding(days: 2))

        #expect(tomorrow.map(\.medicationId) == [ID.heart, ID.eyeDrop, ID.joint, ID.heart, ID.kidney])
        #expect(tomorrow.allSatisfy { $0.status == .pending })
        #expect(later.isEmpty)
    }

    @Test("초대 코드는 K7Q2MX이고 18시간 뒤에 만료된다 [#15 AC-11, FAM-5]")
    func invite() async throws {
        let invite = try await api.invite(familyId: ID.family)

        #expect(invite == Invite(code: "K7Q2MX", expiresAt: DesignTime.now.addingTimeInterval(18 * 3600)))
    }

    @Test("없는 가족을 읽으면 404다 [#15 AC-24]")
    func unknownFamily() async {
        await #expect(throws: ApiError.notFound) { try await api.pets(familyId: "family-none") }
        await #expect(throws: ApiError.notFound) { try await api.medications(familyId: "family-none") }
        await #expect(throws: ApiError.notFound) { try await api.prescriptions(familyId: "family-none") }
        await #expect(throws: ApiError.notFound) { try await api.doses(familyId: "family-none", date: DesignTime.day) }
        await #expect(throws: ApiError.notFound) { try await api.invite(familyId: "family-none") }
    }

    @Test("없는 복용과 약을 부르면 404다 [#15 AC-24]")
    func unknownIds() async {
        await #expect(throws: ApiError.notFound) { try await api.give(doseId: "dose-none", givenAt: nil) }
        await #expect(throws: ApiError.notFound) { try await api.skip(doseId: "dose-none", reason: nil) }
        await #expect(throws: ApiError.notFound) { try await api.cancelRecord(doseId: "dose-none") }
        await #expect(throws: ApiError.notFound) {
            try await api.nudge(doseId: "dose-none", recipientIds: [ID.dad], message: "약 주세요")
        }
        await #expect(throws: ApiError.notFound) { try await api.deleteMedication(medicationId: "med-none") }
    }
}

struct MockApiClientOtherFamilyTests {
    private typealias ID = MockData.ID
    private let api = MockApiClient(clock: FixedClock(DesignTime.now))

    @Test("내가 속한 다른 가족(자취방)은 약과 복용이 비어 있다 [#21 AC-28]")
    func otherFamilyIsEmpty() async throws {
        #expect(try await api.medications(familyId: ID.studio).isEmpty)
        #expect(try await api.prescriptions(familyId: ID.studio).isEmpty)
        #expect(try await api.doses(familyId: ID.studio, date: DesignTime.day).isEmpty)
    }

    @Test("내가 속하지 않은 가족의 약과 복용은 404다 [#21 AC-28]")
    func unknownFamilyIsNotFound() async {
        await #expect(throws: ApiError.notFound) { try await api.medications(familyId: "family-none") }
        await #expect(throws: ApiError.notFound) { try await api.doses(familyId: "family-none", date: DesignTime.day) }
    }
}
