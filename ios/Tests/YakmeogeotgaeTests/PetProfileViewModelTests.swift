import Foundation
import os
import Testing
@testable import YakCore
@testable import Yakmeogeotgae

private final class MovingClock: AppClock {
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

@MainActor
struct PetProfileViewModelTests {
    private typealias ID = MockData.ID

    private final class Exits {
        var messages: [String?] = []
    }

    private let family = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: [])

    private func viewModel(
        _ petId: String = ID.kongi,
        api: any ApiClient,
        readOnly: Bool = false,
        exits: Exits = Exits()
    ) -> PetProfileViewModel {
        PetProfileViewModel(
            family: family,
            petId: petId,
            readOnly: readOnly,
            pets: PetRepository(api: api),
            clock: FixedClock(MockData.designTime),
            errorDelay: {},
            onExit: { exits.messages.append($0) }
        )
    }

    private func api(member: String = ID.taepung) -> MockApiClient {
        MockApiClient(clock: FixedClock(MockData.designTime), currentMemberId: member)
    }

    @Test("불러오면 지금 값이 있고, 바꾸기 전에는 저장이 꺼져 있다. 종류를 바꾸면 아이콘이 풀린다 [#64 AC-1·AC-2]")
    func loadAndDirty() async {
        let viewModel = viewModel(api: api())

        await viewModel.load()

        #expect(viewModel.name.text == "콩이")
        #expect(viewModel.selectedIcon == "dog1")
        #expect(!viewModel.canSave)
        viewModel.species = .cat
        #expect(viewModel.selectedIcon == nil)
        #expect(!viewModel.canSave)
    }

    @Test("같은 이름은 칸 아래 오류, 별로 보낸 이름은 별 문구다 [#64 AC-4]")
    func duplicateNames() async {
        let viewModel = viewModel(api: api())
        await viewModel.load()

        viewModel.name.text = "보리"
        viewModel.save()
        await viewModel.actionTask?.value
        #expect(viewModel.errorMessage == "콩이네에 이미 보리가 있어요")

        viewModel.name.text = "콩 이!"
        #expect(!viewModel.canSave)

        viewModel.name.text = "초코"
        viewModel.save()
        await viewModel.actionTask?.value

        #expect(viewModel.errorMessage == "별이 된 초코의 이름이라 쓸 수 없어요")
        #expect(!viewModel.canSave)
    }

    @Test("별로 보내면 토스트 문구와 함께 나간다 [#64 AC-10]")
    func star() async {
        let exits = Exits()
        let viewModel = viewModel(api: api(), exits: exits)
        await viewModel.load()

        viewModel.starTapped()
        #expect(viewModel.dialog == .confirmStar)
        viewModel.confirmStar()
        await viewModel.actionTask?.value

        #expect(exits.messages == ["콩이를 강아지별로 보냈어요"])
    }

    @Test("기록이 있으면 삭제 대신 알림이 뜬다 [#64 AC-8]")
    func cannotDelete() async {
        let viewModel = viewModel(api: api())
        await viewModel.load()

        viewModel.deleteTapped()

        #expect(viewModel.dialog == .cannotDelete)
    }

    @Test("구성원과 읽기 전용에는 가족장 절이 없다 [#64 AC-7·AC-14]")
    func leaderSection() async {
        let member = viewModel(api: api(member: ID.mom))
        await member.load()
        let readOnly = viewModel(api: api(), readOnly: true)
        await readOnly.load()

        #expect(!member.showsLeaderSection)
        #expect(!readOnly.showsLeaderSection)
        #expect(!readOnly.showsMedications)
    }

    @Test("셋 이상이면 둘째 줄이 외 n개이고 누르면 펼친다 [#64 AC-5·AC-6]")
    func foldedMedications() async {
        let viewModel = viewModel(api: api())
        await viewModel.load()
        let count = viewModel.profile?.medications.count ?? 0
        #expect(count >= 3)
        #expect(viewModel.medicationRows.count == 2)
        #expect(viewModel.medicationRows.first?.subtitle == "매일 오전 8:00 0.5정 · 오후 8:00 0.5정")
        #expect(viewModel.medicationRows.last?.title.hasSuffix("외 \(count - 2)개") == true)

        viewModel.expandMedications()

        #expect(viewModel.medicationRows.count == count)
    }

    @Test("없는 반려동물은 토스트 문구와 함께 나간다 [#64 AC-15]")
    func gone() async {
        let exits = Exits()

        await viewModel("nothing", api: api(), exits: exits).load()

        #expect(exits.messages == ["이미 삭제된 반려동물이에요"])
    }

    @Test("되돌리면 카드가 사라진다 [#64 AC-13]")
    func restore() async throws {
        let viewModel = StarPetsViewModel(familyId: ID.family, pets: PetRepository(api: api()))
        await viewModel.load()
        let item = try #require(viewModel.items.first)
        #expect(item.subtitle.hasSuffix("강아지별로 갔어요"))

        viewModel.requestRestore(item.pet)
        viewModel.confirmRestore()
        await viewModel.actionTask?.value

        #expect(viewModel.items.isEmpty)
    }

    @Test("구성원의 G7은 되돌리기를 받지 않고, 날짜 문구는 별로 보낸 날이다 [#64 AC-12]")
    func starPetsForMember() async throws {
        let viewModel = StarPetsViewModel(familyId: ID.family, pets: PetRepository(api: api(member: ID.mom)))
        await viewModel.load()
        let item = try #require(viewModel.items.first)
        let day = try LocalDate(#require(item.pet.starredAt))

        viewModel.requestRestore(item.pet)

        #expect(!viewModel.isLeader)
        #expect(viewModel.restoreTarget == nil)
        #expect(item.subtitle == "\(day.month)월 \(day.day)일에 강아지별로 갔어요")
    }

    @Test("저장에 성공하면 토스트 없이 나가고, 실패하면 저장 실패 다이얼로그다 [#64 AC-3]")
    func save() async {
        let exits = Exits()
        let controlled = ControlledApi(mock: api())
        let viewModel = viewModel(api: controlled, exits: exits)
        await viewModel.load()
        viewModel.name.text = "콩콩"

        controlled.failPetWrite(with: ApiError.server)
        viewModel.save()
        await viewModel.actionTask?.value
        #expect(viewModel.dialog == .saveFailure)
        #expect(exits.messages.isEmpty)

        controlled.failPetWrite(with: nil)
        viewModel.save()
        await viewModel.actionTask?.value
        #expect(exits.messages == [nil])
    }

    @Test("보내기 실패는 다시 시도 토스트이고, 다시 시도하면 보낸다. 두 번 눌러도 요청은 하나다 [#64 AC-15]")
    func starFailureAndRetry() async {
        let exits = Exits()
        let controlled = ControlledApi(mock: api())
        let viewModel = viewModel(api: controlled, exits: exits)
        await viewModel.load()

        controlled.failPetWrite(with: ApiError.server)
        viewModel.confirmStar()
        viewModel.confirmStar()
        await viewModel.actionTask?.value
        #expect(controlled.petWriteCount == 1)
        #expect(viewModel.consumeToast()?.retry == true)

        controlled.failPetWrite(with: nil)
        viewModel.retryLastAction()
        await viewModel.actionTask?.value
        #expect(exits.messages.count == 1)
    }

    @Test("403은 가족장 아님 토스트다 [#64 AC-15]")
    func forbidden() async {
        let controlled = ControlledApi(mock: api())
        let viewModel = viewModel(api: controlled)
        await viewModel.load()

        controlled.failPetWrite(with: ApiError.forbidden)
        viewModel.confirmStar()
        await viewModel.actionTask?.value

        #expect(viewModel.consumeToast()?.message == "가족장만 할 수 있어요")
    }

    @Test("삭제는 확인 뒤 나간다. 서버가 기록이 있다고 거절하면 알림이다 [#64 AC-9]")
    func delete() async throws {
        let mock = api()
        let pet = try await mock.registerPet(familyId: ID.family, species: .dog, name: "두부", icon: "dog2")
        let controlled = ControlledApi(mock: mock)
        let exits = Exits()
        let viewModel = viewModel(pet.id, api: controlled, exits: exits)
        await viewModel.load()
        viewModel.deleteTapped()
        #expect(viewModel.dialog == .confirmDelete)

        controlled.failPetWrite(with: ApiError.petHasRecords)
        viewModel.confirmDelete()
        await viewModel.actionTask?.value
        #expect(viewModel.dialog == .cannotDelete)

        controlled.failPetWrite(with: nil)
        viewModel.confirmDelete()
        await viewModel.actionTask?.value
        #expect(exits.messages == [nil])
    }

    @Test("불러오지 못하면 G3와 G7은 전체 화면 오류다 [#64 AC-16]")
    func loadFailure() async {
        let controlled = ControlledApi(mock: api())
        controlled.failLoadPets(with: ApiError.server)
        let profile = viewModel(api: controlled)
        let starred = StarPetsViewModel(familyId: ID.family, pets: PetRepository(api: controlled))

        await profile.load()
        await starred.load()

        #expect(profile.loadState == .failed)
        #expect(starred.loadState == .failed)
    }

    @Test("보내기가 409면 다시 불러오고, 404면 없음 토스트로 나간다 [#64 AC-15]")
    func staleAndGone() async {
        let exits = Exits()
        let controlled = ControlledApi(mock: api())
        let viewModel = viewModel(api: controlled, exits: exits)
        await viewModel.load()

        controlled.failPetWrite(with: ApiError.conflict(.stale))
        viewModel.confirmStar()
        await viewModel.actionTask?.value
        #expect(viewModel.consumeToast() == nil)
        #expect(exits.messages.isEmpty)

        controlled.failPetWrite(with: ApiError.notFound)
        viewModel.confirmStar()
        await viewModel.actionTask?.value
        #expect(exits.messages == ["이미 삭제된 반려동물이에요"])
    }

    @Test("되돌리기의 403은 가족장 아님 토스트, 404는 토스트 없이 다시 불러온다 [#64 AC-15]")
    func restoreFailures() async throws {
        let controlled = ControlledApi(mock: api())
        let viewModel = StarPetsViewModel(familyId: ID.family, pets: PetRepository(api: controlled))
        await viewModel.load()
        let item = try #require(viewModel.items.first)

        controlled.failPetWrite(with: ApiError.forbidden)
        viewModel.requestRestore(item.pet)
        viewModel.confirmRestore()
        await viewModel.actionTask?.value
        #expect(viewModel.consumeToast()?.message == "가족장만 할 수 있어요")

        controlled.failPetWrite(with: ApiError.notFound)
        viewModel.requestRestore(item.pet)
        viewModel.confirmRestore()
        await viewModel.actionTask?.value
        #expect(viewModel.consumeToast() == nil)
        #expect(viewModel.items.count == 1)
    }

    @Test("오늘 끝나는 처방이 있으면 자정에 다시 읽어 먹는 약에서 뺀다 [#68]")
    func reloadsAtMidnight() async {
        // 목의 귀약은 시드한 날부터 6일 뒤에 끝난다
        let lastDay = MockData.designTime.addingTimeInterval(6 * 86400)
        let nextMidnight = FamilyCalendar.calendar.startOfDay(for: lastDay.addingTimeInterval(86400))
        let clock = MovingClock(lastDay)
        let waited = OSAllocatedUnfairLock<[TimeInterval]>(initialState: [])
        let viewModel = PetProfileViewModel(
            family: family,
            petId: ID.bori,
            readOnly: false,
            pets: PetRepository(api: api()),
            clock: clock,
            errorDelay: {},
            sleep: { seconds in
                waited.withLock { $0.append(seconds) }
                clock.set(nextMidnight)
            },
            onExit: { _ in }
        )

        await viewModel.load()
        viewModel.expandMedications()
        let before = viewModel.medicationRows.compactMap(\.medicationId)
        await viewModel.midnightTask?.value

        #expect(waited.withLock { $0 } == [nextMidnight.timeIntervalSince(lastDay)])
        #expect(before.contains(ID.earDrop))
        #expect(viewModel.medicationRows.compactMap(\.medicationId) == before.filter { $0 != ID.earDrop })
    }

    @Test("연 채로 자정이 여러 번 지나면 뒤에 끝난 처방도 뺀다 [#137]")
    func reloadsAtEveryMidnight() async throws {
        // 연 날에는 끝나는 처방이 없고, 감기약만 내일 끝난다
        let clock = MovingClock(MockData.designTime)
        let mock = api()
        let medication = try await mock.createMedication(familyId: family.id, name: "감기약", unit: .tablet, memo: nil)
        _ = try await mock.createPrescription(
            petId: ID.bori,
            medicationId: medication.id,
            draft: PrescriptionDraft(
                repeat: .daily,
                times: [DoseTime(time: LocalTime(hour: 23, minute: 0), amount: 1)],
                startDate: LocalDate(MockData.designTime),
                endDate: LocalDate(MockData.designTime).adding(days: 1)
            )
        )
        let viewModel = PetProfileViewModel(
            family: family,
            petId: ID.bori,
            readOnly: false,
            pets: PetRepository(api: mock),
            clock: clock,
            errorDelay: {},
            sleep: { clock.set(clock.now.addingTimeInterval($0)) },
            onExit: { _ in }
        )

        await viewModel.load()
        viewModel.expandMedications()
        await viewModel.midnightTask?.value
        #expect(viewModel.medicationRows.compactMap(\.medicationId).contains(medication.id))
        await viewModel.midnightTask?.value

        #expect(!viewModel.medicationRows.compactMap(\.medicationId).contains(medication.id))
    }

    @Test("자정에 다시 읽기가 실패해도 다음 자정에 다시 읽는다 [#140]")
    func rewatchesAfterFailedReload() async {
        let lastDay = MockData.designTime.addingTimeInterval(6 * 86400)
        let clock = MovingClock(lastDay)
        let mock = api()
        let waits = OSAllocatedUnfairLock(initialState: 0)
        let viewModel = PetProfileViewModel(
            family: family,
            petId: ID.bori,
            readOnly: false,
            pets: PetRepository(api: mock),
            clock: clock,
            errorDelay: {},
            sleep: { seconds in
                clock.set(clock.now.addingTimeInterval(seconds))
                let wait = waits.withLock { $0 += 1; return $0 }
                // 첫 자정에만 오프라인이다
                await mock.simulateFailure(wait == 1 ? URLError(.notConnectedToInternet) : nil)
            },
            onExit: { _ in }
        )

        await viewModel.load()
        viewModel.expandMedications()
        await viewModel.midnightTask?.value
        #expect(viewModel.medicationRows.compactMap(\.medicationId).contains(ID.earDrop))
        await viewModel.midnightTask?.value

        #expect(waits.withLock { $0 } == 2)
        #expect(!viewModel.medicationRows.compactMap(\.medicationId).contains(ID.earDrop))
    }

    @Test("자정 전에 일찍 깨면 다시 기다리지 않는다 [#137]")
    func doesNotRewatchWhenWokenEarly() async {
        let waits = OSAllocatedUnfairLock(initialState: 0)
        let viewModel = PetProfileViewModel(
            family: family,
            petId: ID.bori,
            readOnly: false,
            pets: PetRepository(api: api()),
            clock: FixedClock(MockData.designTime),
            errorDelay: {},
            sleep: { _ in waits.withLock { $0 += 1 } },
            onExit: { _ in }
        )

        await viewModel.load()
        await viewModel.midnightTask?.value
        await viewModel.midnightTask?.value

        #expect(waits.withLock { $0 } == 1)
    }

    @Test("화면을 떠나면 자정 기다림을 멈춘다 [#68]")
    func cancelsMidnightWatch() async {
        let viewModel = PetProfileViewModel(
            family: family,
            petId: ID.bori,
            readOnly: false,
            pets: PetRepository(api: api()),
            clock: FixedClock(MockData.designTime.addingTimeInterval(6 * 86400)),
            errorDelay: {},
            onExit: { _ in }
        )
        await viewModel.load()

        viewModel.cancel()

        #expect(viewModel.midnightTask?.isCancelled == true)
    }

    @Test("종료일이 남은 처방이 없으면 자정을 기다리지 않는다 [#68, #137]")
    func noMidnightWatch() async {
        let viewModel = viewModel(api: api())

        await viewModel.load()

        #expect(viewModel.midnightTask == nil)
    }

    @Test("403 토스트는 check가 아니라 warn 아이콘이다 [#163]")
    func forbiddenToastIcon() {
        #expect(PetToast.forbidden().item {}.icon == .warn)
    }
}
