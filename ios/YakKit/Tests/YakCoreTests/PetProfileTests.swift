import Foundation
import os
import Testing
@testable import YakCore

struct PetProfileTests {
    private typealias ID = MockData.ID

    private func api(member: String = ID.taepung) -> MockApiClient {
        MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: member)
    }

    private func repository(_ api: MockApiClient) -> PetRepository {
        PetRepository(api: api)
    }

    private func profile(_ petId: String, api: MockApiClient) async throws -> PetProfile {
        try await repository(api).profile(familyId: ID.family, petId: petId, today: LocalDate(DesignTime.now))
    }

    @Test("프로필은 진행 중인 처방과 가족장 여부를 담고, 기록이 있으면 삭제할 수 없다 [#64 AC-5·AC-7·AC-8]")
    func kongiProfile() async throws {
        let profile = try await profile(ID.kongi, api: api())

        #expect(profile.pet.name == "콩이")
        #expect(profile.isLeader)
        #expect(!profile.medications.isEmpty)
        #expect(!profile.canDelete)
    }

    @Test("구성원은 가족장이 아니다 [#64 AC-7]")
    func memberProfile() async throws {
        let profile = try await profile(ID.kongi, api: api(member: ID.mom))

        #expect(!profile.isLeader)
    }

    @Test("새로 등록한 반려동물은 삭제할 수 있고, 삭제하면 목록에 없다 [#64 AC-9]")
    func deleteNewPet() async throws {
        let api = api()
        let pet = try await api.registerPet(familyId: ID.family, species: .dog, name: "두부", icon: "dog2")
        #expect(try await profile(pet.id, api: api).canDelete)

        #expect(try await repository(api).delete(familyId: ID.family, petId: pet.id) == .deleted)

        #expect(try await !api.pets(familyId: ID.family).contains { $0.id == pet.id })
    }

    @Test("기록이 있는 반려동물은 삭제를 거절한다 [#64 AC-9, PET-9]")
    func deleteWithRecords() async throws {
        #expect(try await repository(api()).delete(familyId: ID.family, petId: ID.kongi) == .hasRecords)
    }

    @Test("먹였다가 취소한 기록만 있으면 삭제한다 [#140, PET-9, D-158]")
    func deleteWithOnlyCanceledRecords() async throws {
        let clock = SettableClock(MockData.designTime)
        let api = MockApiClient(clock: clock, currentMemberId: ID.taepung)
        let pet = try await api.registerPet(familyId: ID.family, species: .dog, name: "두부", icon: "dog2")
        let medication = try await api.createMedication(familyId: ID.family, name: "감기약", unit: .tablet, memo: nil)
        let today = LocalDate(clock.now)
        _ = try await api.createPrescription(
            petId: pet.id,
            medicationId: medication.id,
            draft: PrescriptionDraft(
                repeat: .daily,
                times: [DoseTime(time: LocalTime(hour: 20, minute: 30), amount: 1)],
                startDate: today,
                endDate: nil
            )
        )
        clock.set(today.at(LocalTime(hour: 20, minute: 40)))
        let dose = try #require(try await api.doses(familyId: ID.family, date: today).first { $0.petId == pet.id })
        _ = try await api.give(doseId: dose.id, givenAt: nil)
        _ = try await api.cancelRecord(doseId: dose.id)

        #expect(try await repository(api).delete(familyId: ID.family, petId: pet.id) == .deleted)
    }

    @Test("구성원은 삭제, 별로 보내기, 되돌리기가 403이다 [#64 AC-15, PET-5]")
    func memberForbidden() async {
        let api = api(member: ID.mom)

        await #expect(throws: ApiError.forbidden) { try await api.deletePet(familyId: ID.family, petId: ID.kongi) }
        await #expect(throws: ApiError.forbidden) { try await api.starPet(familyId: ID.family, petId: ID.kongi) }
        await #expect(throws: ApiError.forbidden) { try await api.unstarPet(familyId: ID.family, petId: ID.choco) }
    }

    @Test("구성원도 정보를 고친다. 다른 반려동물의 이름이면 같은 이름이다 [#64 AC-3·AC-4, PET-5, PET-8]")
    func update() async throws {
        let api = api(member: ID.mom)

        let saved = try await repository(api).update(
            familyId: ID.family, petId: ID.kongi, species: .cat, name: " 콩콩 ", icon: "cat2"
        )
        guard case let .saved(pet) = saved else {
            Issue.record("저장 안 됨")
            return
        }
        #expect(pet.name == "콩콩")
        #expect(pet.species == .cat)

        let duplicate = try await repository(api).update(
            familyId: ID.family, petId: ID.kongi, species: .cat, name: "보리", icon: "cat2"
        )
        #expect(duplicate == .duplicateName)
    }

    @Test("별로 보내면 진행 중인 처방이 끝나고, 놓침이 아닌 기록 없는 복용이 없어진다 [#64 AC-11, PET-6]")
    func star() async throws {
        let api = api()
        let today = LocalDate(DesignTime.now)
        let before = try await api.doses(familyId: ID.family, date: today).filter { $0.petId == ID.kongi }

        #expect(before.contains { $0.activeRecord == nil && $0.status != .missed })

        try await api.starPet(familyId: ID.family, petId: ID.kongi)

        let pet = try #require(try await api.pets(familyId: ID.family).first { $0.id == ID.kongi })
        #expect(pet.starredAt == DesignTime.now)
        let prescriptions = try await api.prescriptions(familyId: ID.family).filter { $0.petId == ID.kongi }
        #expect(prescriptions.allSatisfy { !$0.isOngoing(on: today) })
        let after = try await api.doses(familyId: ID.family, date: today).filter { $0.petId == ID.kongi }
        #expect(after == before.filter { $0.activeRecord != nil || $0.status == .missed })
    }

    @Test("되돌리면 별에서 돌아오고 끝난 처방은 그대로다 [#64 AC-13, PET-7]")
    func unstar() async throws {
        let api = api()
        try await api.starPet(familyId: ID.family, petId: ID.bori)

        try await api.unstarPet(familyId: ID.family, petId: ID.bori)

        let pet = try #require(try await api.pets(familyId: ID.family).first { $0.id == ID.bori })
        #expect(pet.starredAt == nil)
        let prescriptions = try await api.prescriptions(familyId: ID.family).filter { $0.petId == ID.bori }
        #expect(prescriptions.allSatisfy { $0.endedAt != nil })
    }

    @Test("이미 별로 보낸 반려동물을 다시 보내거나, 보내지 않은 반려동물을 되돌리면 404다 [109 AC-8]")
    func starStateNotFound() async {
        let api = api()

        await #expect(throws: ApiError.notFound) { try await api.starPet(familyId: ID.family, petId: ID.choco) }
        await #expect(throws: ApiError.notFound) { try await api.unstarPet(familyId: ID.family, petId: ID.kongi) }
    }

    @Test("별이 된 목록은 별로 보낸 반려동물과 가족장 여부다 [#64 AC-12]")
    func starred() async throws {
        let starred = try await repository(api()).starred(familyId: ID.family)

        #expect(starred.pets.map(\.name) == ["초코"])
        #expect(starred.isLeader)
    }
}

private final class SettableClock: AppClock {
    private let current: OSAllocatedUnfairLock<Date>

    init(_ now: Date) {
        current = OSAllocatedUnfairLock(initialState: now)
    }

    var now: Date {
        current.withLock { $0 }
    }

    func set(_ date: Date) {
        current.withLock { $0 = date }
    }
}
