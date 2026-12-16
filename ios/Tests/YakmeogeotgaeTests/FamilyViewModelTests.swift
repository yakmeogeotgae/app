import Foundation
import os
import Testing
import YakCore
@testable import Yakmeogeotgae

/// 테스트가 옮기는 시계.
private final class TestClock: AppClock {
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

    func advance(_ seconds: TimeInterval) {
        current.withLock { $0 = $0.addingTimeInterval(seconds) }
    }
}

private typealias ID = MockData.ID
private typealias Code = MockData.Code
private let start = MockData.designTime

/// 지연이 끝난 뒤 상태가 반영될 때까지 메인 액터를 양보한다.
@MainActor
private func settle() async {
    for _ in 0 ..< 30 {
        await Task.yield()
    }
}

private func repository(
    api: MockApiClient = MockApiClient(clock: FixedClock(start)),
    store: InMemoryLastFamilyStore = InMemoryLastFamilyStore()
) -> FamilyRepository {
    FamilyRepository(api: api, lastFamilyStore: store)
}

// MARK: - B4 가족 이름

@MainActor
struct FamilyNameViewModelTests {
    private func makeViewModel(
        api: MockApiClient = MockApiClient(clock: FixedClock(start)),
        gate: Gate = Gate(),
        onCreated: @escaping @MainActor (Family) -> Void = { _ in }
    ) -> FamilyNameViewModel {
        FamilyNameViewModel(family: repository(api: api), errorDelay: { try await gate.wait() }, onCreated: onCreated)
    }

    @Test("처음에는 빈 칸, 0자, 추천 칩 셋이고 가족 만들기가 꺼져 있다 [#18 AC-3]")
    func initialState() {
        let viewModel = makeViewModel()

        #expect(viewModel.name.text.isEmpty)
        #expect(viewModel.name.count == 0)
        #expect(viewModel.name.maxLength == 30)
        #expect(viewModel.suggestions == ["콩이네", "우리 가족", "본가"])
        #expect(!viewModel.canSubmit)
        #expect(viewModel.name.errorMessage == nil)
    }

    @Test("추천 칩을 누르면 칸에 그 글자가 들어간다 [#18 AC-4]")
    func chooseSuggestion() {
        let viewModel = makeViewModel()

        viewModel.choose("우리 가족")

        #expect(viewModel.name.text == "우리 가족")
        #expect(viewModel.canSubmit)
    }

    @Test("허용하지 않는 문자는 입력을 멈춘 뒤에만 문자 오류다 [#18 AC-5, FAM-10, MEM-8]")
    func invalidAfterPause() async {
        let gate = Gate()
        let viewModel = makeViewModel(gate: gate)

        viewModel.name.text = "우리집!"
        await settle()
        #expect(viewModel.name.visibleError == nil)

        gate.open()
        await settle()
        #expect(viewModel.name.visibleError == .invalidCharacters)
        #expect(!viewModel.canSubmit)
    }

    @Test("31자는 입력을 받고 길이 오류다. 30자는 받는다 [#18 AC-6, FAM-10]")
    func tooLong() async {
        let gate = Gate()
        let viewModel = makeViewModel(gate: gate)

        viewModel.name.text = String(repeating: "가", count: 31)
        gate.open()
        await settle()
        #expect(viewModel.name.text.count == 31)
        #expect(viewModel.name.visibleError == .tooLong)
        #expect(!viewModel.canSubmit)

        viewModel.name.text = String(repeating: "가", count: 30)
        #expect(viewModel.name.visibleError == nil)
        #expect(viewModel.canSubmit)
    }

    @Test("비었거나 공백만 있으면 버튼만 꺼지고 오류 문구는 없다 [#18 AC-7]", arguments: ["", "   "])
    func blank(text: String) async {
        let gate = Gate()
        let viewModel = makeViewModel(gate: gate)

        viewModel.name.text = "가"
        viewModel.name.text = text
        gate.open()
        await settle()

        #expect(viewModel.name.visibleError == nil)
        #expect(viewModel.name.errorMessage == nil)
        #expect(!viewModel.canSubmit)
    }

    @Test("가족 만들기를 누르면 줄인 이름으로 만들고 그 가족을 넘긴다 [#18 AC-8]")
    func submit() async {
        var created: Family?
        let viewModel = makeViewModel(onCreated: { created = $0 })
        viewModel.name.text = "  콩이   본가 "

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(created?.name == "콩이 본가")
        #expect(created?.leaderId == ID.taepung)
    }

    @Test("요청 중에 다시 누르면 요청을 한 번만 보낸다 [#18 AC-9]")
    func doubleSubmit() async throws {
        let api = MockApiClient(clock: FixedClock(start))
        var count = 0
        let viewModel = makeViewModel(api: api, onCreated: { _ in count += 1 })
        viewModel.name.text = "본가"

        viewModel.submit()
        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(count == 1)
        #expect(try await api.families().count == 3)
    }

    @Test("만드는 중에 밀어서 돌아가 새 가족 이름 화면에서 다시 눌러도 요청을 한 번만 보낸다 [#18 AC-9]")
    func doubleSubmitAcrossScreens() async throws {
        let api = MockApiClient(clock: FixedClock(start))
        let requests = FamilyRequestGate()
        let first = FamilyNameViewModel(
            family: repository(api: api),
            errorDelay: {},
            requests: requests,
            onCreated: { _ in }
        )
        let second = FamilyNameViewModel(
            family: repository(api: api),
            errorDelay: {},
            requests: requests,
            onCreated: { _ in }
        )
        first.name.text = "본가"
        second.name.text = "우리 가족"

        first.submit()
        #expect(!second.canSubmit)
        second.submit()
        await first.submitTask?.value
        await second.submitTask?.value

        #expect(try await api.families().count == 3)
        #expect(second.canSubmit)
    }

    @Test("만들기가 실패하면 저장 실패 다이얼로그이고 이름은 그대로, 다시 시도하면 만든다 [#18 AC-10]")
    func failureAndRetry() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateFailure(URLError(.notConnectedToInternet))
        var created: Family?
        let viewModel = makeViewModel(api: api, onCreated: { created = $0 })
        viewModel.name.text = "본가"

        viewModel.submit()
        await viewModel.submitTask?.value
        #expect(viewModel.showsSaveFailure)
        #expect(viewModel.name.text == "본가")
        #expect(viewModel.canSubmit)

        await api.simulateFailure(nil)
        viewModel.retry()
        await viewModel.submitTask?.value
        #expect(!viewModel.showsSaveFailure)
        #expect(created?.name == "본가")
    }
}

// MARK: - B3 반려동물 등록

@MainActor
struct PetRegisterViewModelTests {
    private let studio = Family(id: ID.studio, name: "자취방", leaderId: ID.mom, members: [])

    private func makeViewModel(
        api: MockApiClient = MockApiClient(clock: FixedClock(start)),
        family: Family? = nil,
        onFinished: @escaping @MainActor () -> Void = {}
    ) -> PetRegisterViewModel {
        PetRegisterViewModel(
            family: family ?? studio,
            pets: PetRepository(api: api),
            errorDelay: {},
            onFinished: onFinished
        )
    }

    @Test("처음에는 강아지, 아이콘 없음, 빈 이름이고 등록하기가 꺼져 있다 [#18 AC-11]")
    func initialState() {
        let viewModel = makeViewModel()

        #expect(viewModel.species == .dog)
        #expect(viewModel.selectedIcon == nil)
        #expect(viewModel.icons == ["dog1", "dog2", "dog3", "dog4"])
        #expect(!viewModel.canSubmit)
    }

    @Test("종류를 바꾸면 그 종류의 아이콘 4개가 되고 고른 아이콘이 풀린다 [#18 AC-12]")
    func switchSpecies() {
        let viewModel = makeViewModel()
        viewModel.selectedIcon = "dog2"

        viewModel.species = .cat

        #expect(viewModel.icons == ["cat1", "cat2", "cat3", "cat4"])
        #expect(viewModel.selectedIcon == nil)
    }

    @Test("아이콘과 규칙에 맞는 이름이 모두 있어야 등록하기가 켜진다 [#18 AC-13·14, PET-4, PET-8]")
    func canSubmit() {
        let viewModel = makeViewModel()

        viewModel.name.text = "두부"
        #expect(!viewModel.canSubmit)
        viewModel.selectedIcon = "dog1"
        #expect(viewModel.canSubmit)
        viewModel.name.text = "두부!"
        #expect(!viewModel.canSubmit)
        viewModel.name.text = String(repeating: "가", count: 31)
        #expect(!viewModel.canSubmit)
    }

    @Test("등록하면 그 가족의 반려동물이 되고 오늘 화면으로 간다 [#18 AC-14]")
    func submit() async throws {
        let api = MockApiClient(clock: FixedClock(start))
        var finished = false
        let viewModel = makeViewModel(api: api, onFinished: { finished = true })
        viewModel.species = .cat
        viewModel.selectedIcon = "cat3"
        viewModel.name.text = " 두부 "

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(finished)
        let pets = try await api.pets(familyId: ID.studio)
        #expect(pets.last?.name == "두부")
        #expect(pets.last?.species == .cat)
        #expect(pets.last?.icon == "cat3")
    }

    @Test("같은 이름이면 가족 이름과 받침에 맞는 조사로 알리고, 이름을 바꾸면 사라진다 [#18 AC-15, PET-8]")
    func duplicate() async {
        var finished = false
        let kongine = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: [])
        let viewModel = makeViewModel(family: kongine, onFinished: { finished = true })
        viewModel.selectedIcon = "dog1"
        viewModel.name.text = "콩이"

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(!finished)
        #expect(viewModel.isDuplicate)
        #expect(viewModel.errorMessage == "콩이네에 이미 콩이가 있어요")
        #expect(!viewModel.canSubmit)

        viewModel.name.text = "콩순"
        #expect(viewModel.errorMessage == nil)
        #expect(viewModel.canSubmit)
    }

    @Test("받침이 있는 이름은 이를 붙인다 [#18 AC-15, 10-exceptions 3절]")
    func duplicateWithFinalConsonant() async throws {
        let api = MockApiClient(clock: FixedClock(start))
        _ = try await api.registerPet(familyId: ID.studio, species: .dog, name: "보름", icon: "dog1")
        let viewModel = makeViewModel(api: api)
        viewModel.selectedIcon = "dog1"
        viewModel.name.text = "보름"

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(viewModel.errorMessage == "자취방에 이미 보름이 있어요")
    }

    @Test("등록이 실패하면 저장 실패 다이얼로그이고 고른 것은 그대로다 [#18 AC-16]")
    func failure() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateFailure(ApiError.server)
        let viewModel = makeViewModel(api: api)
        viewModel.species = .cat
        viewModel.selectedIcon = "cat2"
        viewModel.name.text = "두부"

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(viewModel.showsSaveFailure)
        #expect(viewModel.species == .cat)
        #expect(viewModel.selectedIcon == "cat2")
        #expect(viewModel.name.text == "두부")
    }

    @Test("나중에 할게요는 등록 없이 오늘 화면으로 간다 [#18 AC-17, PET-11]")
    func skip() async throws {
        let api = MockApiClient(clock: FixedClock(start))
        var finished = false
        let viewModel = makeViewModel(api: api, onFinished: { finished = true })

        viewModel.skip()

        #expect(finished)
        #expect(try await api.pets(familyId: ID.studio).count == 1)
    }
}

// MARK: - B2 초대 코드, B5 참여 확인

@MainActor
struct JoinCodeViewModelTests {
    private func makeViewModel(
        api: MockApiClient,
        clock: TestClock = TestClock(start),
        store: InMemoryLastFamilyStore = InMemoryLastFamilyStore(),
        gate: Gate = Gate(),
        onFound: @escaping @MainActor (InviteCheck, String) -> Void = { _, _ in },
        onEnter: @escaping @MainActor (Family) -> Void = { _ in },
        hold: Gate? = nil,
        onHold: @escaping @MainActor (Duration) -> Void = { _ in }
    ) -> JoinCodeViewModel {
        JoinCodeViewModel(
            family: repository(api: api, store: store),
            clock: clock,
            tick: {
                try await gate.wait()
                clock.advance(1)
            },
            onFound: onFound,
            onEnter: onEnter,
            hold: { duration in
                await onHold(duration)
                try await hold?.wait()
            }
        )
    }

    @Test("틀린 코드는 0.6초 동안 보인 뒤 비운다 [#38 AC-8]")
    func clearsAfterHold() async {
        let hold = Gate()
        var held: [Duration] = []
        let viewModel = makeViewModel(
            api: MockApiClient(clock: FixedClock(start)), hold: hold, onHold: { held.append($0) }
        )
        viewModel.code = "ZZZZZZ"

        viewModel.submit("ZZZZZZ")
        await viewModel.checkTask?.value
        #expect(viewModel.code == "ZZZZZZ")
        #expect(viewModel.error == .invalidCode)

        hold.open()
        await viewModel.clearTask?.value
        #expect(held == [.milliseconds(600)])
        #expect(viewModel.code.isEmpty)
        #expect(viewModel.error == .invalidCode)
    }

    @Test("비우기 전에 글자를 고치면 비우지 않는다 [#38 AC-8]")
    func editedDuringHold() async {
        let hold = Gate()
        let viewModel = makeViewModel(api: MockApiClient(clock: FixedClock(start)), hold: hold)
        viewModel.code = "ZZZZZZ"

        viewModel.submit("ZZZZZZ")
        await viewModel.checkTask?.value
        viewModel.code = "ZZZZZ"

        hold.open()
        await viewModel.clearTask?.value
        #expect(viewModel.code == "ZZZZZ")
        #expect(viewModel.error == nil)
    }

    @Test("6자리가 차면 확인하고, 참여하지 않은 가족이면 참여 확인으로 간다 [#18 AC-20·24]")
    func found() async {
        var found: (InviteCheck, String)?
        let viewModel = makeViewModel(api: MockApiClient(clock: FixedClock(start)), onFound: { found = ($0, $1) })

        viewModel.code = Code.parents
        viewModel.submit(Code.parents)
        await viewModel.checkTask?.value

        #expect(found?.0 == InviteCheck(familyId: ID.parents, familyName: "본가", joined: false))
        #expect(found?.1 == Code.parents)
        #expect(viewModel.code.isEmpty)
    }

    @Test("확인하는 중에 화면을 떠나면 결과로 참여 확인을 열지 않는다")
    func cancelledCheck() async {
        var found = 0
        let viewModel = makeViewModel(api: MockApiClient(clock: FixedClock(start)), onFound: { _, _ in found += 1 })

        viewModel.submit(Code.parents)
        viewModel.cancel()
        await viewModel.checkTask?.value

        #expect(found == 0)
    }

    @Test("확인하는 동안 다시 보내지 않는다 [#18 AC-20]")
    func checkOnce() async {
        var count = 0
        let viewModel = makeViewModel(api: MockApiClient(clock: FixedClock(start)), onFound: { _, _ in count += 1 })

        viewModel.submit(Code.parents)
        viewModel.submit(Code.parents)
        await viewModel.checkTask?.value

        #expect(count == 1)
    }

    @Test("6자리가 아니면 확인하지 않는다 [#18 AC-20, FAM-11]")
    func shortCode() {
        let viewModel = makeViewModel(api: MockApiClient(clock: FixedClock(start)))

        viewModel.submit("KG4A2")

        #expect(!viewModel.isChecking)
    }

    @Test("없는 코드면 칸을 비우고 없는 코드 오류이고, 다시 입력하면 오류가 사라진다 [#18 AC-21]")
    func invalid() async {
        let viewModel = makeViewModel(api: MockApiClient(clock: FixedClock(start)))
        viewModel.code = "ZZZZZZ"

        viewModel.submit("ZZZZZZ")
        await viewModel.checkTask?.value
        await viewModel.clearTask?.value
        #expect(viewModel.error == .invalidCode)
        #expect(viewModel.isError)
        #expect(viewModel.code.isEmpty)
        #expect(viewModel.errorMessage == "없는 코드예요. 다시 확인해 주세요")

        viewModel.code = "K"
        #expect(viewModel.error == nil)
    }

    @Test("차단된 가족의 코드면 위키 문구로 알린다 [#18 AC-22, FAM-14]")
    func banned() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateRemoval(familyId: ID.parents)
        let hold = Gate()
        let viewModel = makeViewModel(api: api, hold: hold)
        viewModel.code = Code.parents

        viewModel.submit(Code.parents)
        await viewModel.checkTask?.value
        #expect(viewModel.code == Code.parents)
        hold.open()
        await viewModel.clearTask?.value

        #expect(viewModel.code.isEmpty)
        #expect(viewModel.error == .banned)
        #expect(viewModel.errorMessage == "이 가족에 참여할 수 없어요. 가족장에게 확인해 주세요.")
    }

    @Test("이미 참여한 가족이면 다이얼로그를 띄우고, 확인하면 그 가족을 저장하고 들어간다 [#18 AC-23·37, FAM-13]")
    func alreadyJoined() async {
        let store = InMemoryLastFamilyStore()
        var entered: Family?
        let viewModel = makeViewModel(
            api: MockApiClient(clock: FixedClock(start)),
            store: store,
            onEnter: { entered = $0 }
        )

        viewModel.submit(Code.kongine.lowercased())
        await viewModel.checkTask?.value
        #expect(viewModel.alreadyJoined?.name == "콩이네")
        #expect(entered == nil)

        viewModel.confirmAlreadyJoined()
        await viewModel.checkTask?.value
        #expect(entered?.id == ID.family)
        #expect(viewModel.alreadyJoined == nil)
        #expect(await store.load() == ID.family)
    }

    @Test("다섯 번째로 틀리면 잠그고 남은 시간이 1초마다 줄고, 풀리는 시각에 풀린다 [#18 AC-25, FAM-21]")
    func lockCountdown() async {
        let clock = TestClock(start)
        let gate = Gate()
        let api = MockApiClient(clock: clock)
        for _ in 0 ..< 4 {
            _ = try? await api.checkInvite(code: "ZZZZZZ")
        }
        let viewModel = makeViewModel(api: api, clock: clock, gate: gate)

        viewModel.submit("ZZZZZZ")
        await viewModel.checkTask?.value
        await settle()
        #expect(viewModel.isLocked)
        #expect(viewModel.remainingSeconds == 600)
        #expect(viewModel.lockMessage == "10분 0초 뒤에 다시 입력할 수 있어요")

        gate.open()
        await settle()
        #expect(viewModel.remainingSeconds == 599)
        #expect(viewModel.lockMessage == "9분 59초 뒤에 다시 입력할 수 있어요")

        viewModel.submit(Code.parents)
        #expect(!viewModel.isChecking)

        clock.set(start.addingTimeInterval(598))
        gate.open()
        await settle()
        #expect(viewModel.isLocked)
        #expect(viewModel.remainingSeconds == 1)

        gate.open()
        await settle()
        #expect(!viewModel.isLocked)
        #expect(viewModel.error == nil)
        #expect(viewModel.code.isEmpty)
        viewModel.cancel()
    }

    @Test("참여 확인에서 거절돼 돌아오면 그 거절을 보여 준다 [#18 AC-30]")
    func applyRejection() {
        let viewModel = makeViewModel(api: MockApiClient(clock: FixedClock(start)))
        viewModel.code = "KG4A2P"

        viewModel.apply(.banned)

        #expect(viewModel.error == .banned)
        #expect(viewModel.code.isEmpty)
    }

    @Test("확인이 오프라인이면 저장 실패 다이얼로그이고, 다시 시도는 같은 코드로 확인한다 [#18 AC-26]")
    func offlineAndRetry() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateFailure(URLError(.notConnectedToInternet))
        var found: InviteCheck?
        let viewModel = makeViewModel(api: api, onFound: { check, _ in found = check })
        viewModel.code = Code.parents

        viewModel.submit(Code.parents)
        await viewModel.checkTask?.value
        #expect(viewModel.showsSaveFailure)
        #expect(viewModel.code == Code.parents)

        await api.simulateFailure(nil)
        viewModel.retry()
        await viewModel.checkTask?.value
        #expect(found?.familyId == ID.parents)
    }
}

@MainActor
struct JoinConfirmViewModelTests {
    private let check = InviteCheck(familyId: ID.parents, familyName: "본가", joined: false)

    private func makeViewModel(
        api: MockApiClient = MockApiClient(clock: FixedClock(start)),
        store: InMemoryLastFamilyStore = InMemoryLastFamilyStore(),
        code: String = Code.parents,
        onJoined: @escaping @MainActor (Family) -> Void = { _ in },
        onRejected: @escaping @MainActor (JoinRejection) -> Void = { _ in }
    ) -> JoinConfirmViewModel {
        JoinConfirmViewModel(
            check: check,
            code: code,
            family: repository(api: api, store: store),
            onJoined: onJoined,
            onRejected: onRejected
        )
    }

    @Test("참여하기를 누르면 참여하고 그 가족을 저장해 넘긴다. 다시 눌러도 한 번이다 [#18 AC-28·37]")
    func join() async {
        let store = InMemoryLastFamilyStore()
        var joined: [Family] = []
        let viewModel = makeViewModel(store: store, onJoined: { joined.append($0) })

        viewModel.join()
        viewModel.join()
        await viewModel.joinTask?.value

        #expect(joined.map(\.id) == [ID.parents])
        #expect(await store.load() == ID.parents)
    }

    @Test("참여가 404, 403, 429로 거절되면 그 거절을 넘긴다 [#18 AC-30]")
    func rejected() async {
        let api = MockApiClient(clock: FixedClock(start))
        var rejections: [JoinRejection] = []

        await makeViewModel(api: api, code: "ZZZZZZ", onRejected: { rejections.append($0) }).joinAndWait()
        await api.simulateRemoval(familyId: ID.parents)
        await makeViewModel(api: api, onRejected: { rejections.append($0) }).joinAndWait()

        #expect(rejections == [.invalidCode, .banned])
    }

    @Test("참여가 다섯 번째로 틀려 429로 거절되면 잠금 거절을 넘기고, 초대 코드 화면이 잠긴다 [#18 AC-30, AC-25, FAM-21]")
    func limited() async {
        let clock = TestClock(start)
        let api = MockApiClient(clock: clock)
        for _ in 0 ..< 4 {
            _ = try? await api.checkInvite(code: "ZZZZZZ")
        }
        var rejections: [JoinRejection] = []

        await makeViewModel(api: api, code: "ZZZZZZ", onRejected: { rejections.append($0) }).joinAndWait()

        #expect(rejections == [.limited(until: start.addingTimeInterval(600))])
        let joinCode = JoinCodeViewModel(
            family: repository(api: api),
            clock: clock,
            tick: { try await Gate().wait() },
            onFound: { _, _ in },
            onEnter: { _ in }
        )
        joinCode.code = "ZZZZ"
        joinCode.apply(.limited(until: start.addingTimeInterval(600)))
        await settle()
        #expect(joinCode.isLocked)
        #expect(joinCode.code.isEmpty)
        #expect(joinCode.lockMessage == "10분 0초 뒤에 다시 입력할 수 있어요")
        joinCode.cancel()
    }

    @Test("화면을 떠난 뒤 참여가 끝나면 그 가족으로 들어가고, 거절은 버린다 [#18 AC-28, AC-30]")
    func afterLeaving() async {
        let api = MockApiClient(clock: FixedClock(start))
        var joined: [Family] = []
        var rejections: [JoinRejection] = []

        let success = makeViewModel(api: api, onJoined: { joined.append($0) })
        success.join()
        success.cancel()
        #expect(success.joinTask?.isCancelled == false)
        await success.joinTask?.value
        let rejected = makeViewModel(api: api, code: "ZZZZZZ", onRejected: { rejections.append($0) })
        rejected.join()
        rejected.cancel()
        await rejected.joinTask?.value

        #expect(joined.map(\.id) == [ID.parents])
        #expect(rejections.isEmpty)
    }

    @Test("참여 중에 밀어서 돌아가 다시 참여 확인을 열어도 참여를 한 번만 보낸다 [#18 AC-28]")
    func joinOnceAcrossScreens() async {
        let api = MockApiClient(clock: FixedClock(start))
        let requests = FamilyRequestGate()
        var joined = 0
        let first = JoinConfirmViewModel(
            check: check,
            code: Code.parents,
            family: repository(api: api),
            requests: requests,
            onJoined: { _ in joined += 1 },
            onRejected: { _ in }
        )
        let second = JoinConfirmViewModel(
            check: check,
            code: Code.parents,
            family: repository(api: api),
            requests: requests,
            onJoined: { _ in joined += 1 },
            onRejected: { _ in }
        )

        first.join()
        #expect(!second.canJoin)
        second.join()
        await first.joinTask?.value
        await second.joinTask?.value

        #expect(joined == 1)
    }

    @Test("참여가 오프라인이면 저장 실패 다이얼로그다 [#18 AC-30]")
    func offline() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateFailure(URLError(.timedOut))
        let viewModel = makeViewModel(api: api)

        await viewModel.joinAndWait()

        #expect(viewModel.showsSaveFailure)
    }
}

private extension JoinConfirmViewModel {
    func joinAndWait() async {
        join()
        await joinTask?.value
    }
}

// MARK: - B6 내보내짐, B7 가족 바꾸기, 앱 열기

@MainActor
struct KickedAndSwitchTests {
    @Test("안내를 확인하면 다음 안내를 보여 주고, 모두 확인하면 남은 가족을 넘긴다 [#18 AC-32, NOTI-6]")
    func kickedTwice() async throws {
        let api = MockApiClient(clock: FixedClock(start), currentMemberId: ID.mom)
        await api.simulateRemoval(familyId: ID.family)
        let notices = try await api.removalNotices() + [RemovalNotice(familyId: "family-gone", familyName: "옛집")]
        var finished: Family??
        let viewModel = KickedViewModel(notices: notices, family: repository(api: api), onFinished: { finished = $0 })

        viewModel.confirm()
        await viewModel.confirmTask?.value
        #expect(viewModel.notice?.familyName == "옛집")
        #expect(finished == nil)

        viewModel.confirm()
        await viewModel.confirmTask?.value
        #expect(finished??.id == ID.studio)
        #expect(try await api.removalNotices().isEmpty)
    }

    @Test("남은 가족이 없으면 nil을 넘겨 가족 시작으로 간다 [#18 AC-32, FAM-19]")
    func kickedWithoutFamily() async throws {
        let api = MockApiClient(clock: FixedClock(start), currentMemberId: ID.sister)
        await api.simulateRemoval(familyId: ID.family)
        var finished: Family??
        let viewModel = try await KickedViewModel(
            notices: api.removalNotices(),
            family: repository(api: api),
            onFinished: { finished = $0 }
        )

        viewModel.confirm()
        await viewModel.confirmTask?.value

        #expect(finished == .some(nil))
    }

    @Test("확인이 실패하면 저장 실패 다이얼로그이고 안내는 그대로다 [#18 AC-32]")
    func kickedFailure() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateFailure(ApiError.server)
        let viewModel = KickedViewModel(
            notices: [RemovalNotice(familyId: ID.family, familyName: "콩이네")],
            family: repository(api: api),
            onFinished: { _ in }
        )

        viewModel.confirm()
        await viewModel.confirmTask?.value

        #expect(viewModel.showsSaveFailure)
        #expect(viewModel.notice?.familyName == "콩이네")
    }

    @Test("마지막 안내를 확인한 뒤 가족을 읽지 못하면 안내를 남기고, 다시 시도하면 남은 가족으로 간다 [#18 AC-32]")
    func kickedFamiliesFailure() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateFamiliesFailure(ApiError.server)
        var finished: [Family?] = []
        let viewModel = KickedViewModel(
            notices: [RemovalNotice(familyId: ID.family, familyName: "콩이네")],
            family: repository(api: api),
            onFinished: { finished.append($0) }
        )

        viewModel.confirm()
        await viewModel.confirmTask?.value
        #expect(viewModel.showsSaveFailure)
        #expect(viewModel.notice?.familyName == "콩이네")
        #expect(finished.isEmpty)

        await api.simulateFamiliesFailure(nil)
        viewModel.retry()
        await viewModel.confirmTask?.value

        #expect(finished.count == 1)
        #expect(viewModel.notice == nil)
    }

    @Test("가족 바꾸기 시트는 가족마다 구성원 수, 반려동물 수, 가족장을 보여 준다 [#18 AC-33, B7]")
    func switchRows() async {
        let viewModel = FamilySwitchViewModel(family: repository(), currentFamilyId: ID.family, onSelect: { _ in })

        await viewModel.load()

        #expect(viewModel.summaries.map(\.family.name) == ["콩이네", "자취방"])
        #expect(viewModel.summaries.map(viewModel.subtitle(for:)) == [
            "구성원 4명 · 반려동물 2마리 · 가족장",
            "구성원 2명 · 반려동물 1마리",
        ])
    }

    @Test("다른 가족을 고르면 마지막으로 본 가족으로 저장하고 넘긴다 [#18 AC-34·37]")
    func switchSelect() async throws {
        let store = InMemoryLastFamilyStore(familyId: ID.family)
        var selected: Family?
        let viewModel = FamilySwitchViewModel(
            family: repository(store: store),
            currentFamilyId: ID.family,
            onSelect: { selected = $0 }
        )
        await viewModel.load()

        try viewModel.select(#require(viewModel.summaries.last))
        await viewModel.selectTask?.value

        #expect(selected?.id == ID.studio)
        #expect(await store.load() == ID.studio)
    }

    @Test("탭 화면은 마지막으로 본 가족을 불러온다 [#18 AC-36]")
    func loadLastFamily() async {
        var loaded: Family??
        let viewModel = FamilyLoadViewModel(
            family: repository(store: InMemoryLastFamilyStore(familyId: ID.studio)),
            onLoaded: { loaded = $0 }
        )

        await viewModel.load()

        #expect(loaded??.id == ID.studio)
    }

    @Test("가족 바꾸기 시트를 불러오지 못하면 빈 목록이고 이유를 남긴다 [#18 AC-33]")
    func switchLoadFails() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateFailure(URLError(.notConnectedToInternet))
        let viewModel = FamilySwitchViewModel(
            family: repository(api: api),
            currentFamilyId: ID.family,
            onSelect: { _ in }
        )

        await viewModel.load()

        #expect(viewModel.summaries.isEmpty)
        #expect(viewModel.error == .offline)
    }

    @Test("마지막으로 본 가족을 불러오지 못하면 화면을 넘기지 않고 이유를 남긴다 [#18 AC-36]")
    func loadLastFamilyFails() async {
        let api = MockApiClient(clock: FixedClock(start))
        await api.simulateFailure(ApiError.server)
        var loaded: Family??
        let viewModel = FamilyLoadViewModel(family: repository(api: api), onLoaded: { loaded = $0 })

        await viewModel.load()

        #expect(loaded == nil)
        #expect(viewModel.error == .server)
    }

    @Test("로그인돼 있고 내보내짐 안내가 있으면 스플래시 뒤 안내로 간다 [#18 AC-31, NOTI-6]")
    func splashShowsNotices() async {
        let api = MockApiClient(clock: FixedClock(start), currentMemberId: ID.sister)
        await api.simulateRemoval(familyId: ID.family)
        var notices: [RemovalNotice] = []
        var destination: LaunchDestination?
        let viewModel = SplashViewModel(
            auth: AuthRepository(
                api: api,
                tokenStore: InMemoryTokenStore(tokens: AuthTokens(accessToken: "a", refreshToken: "r"))
            ),
            family: repository(api: api),
            onFinish: { destination = $0 },
            onRemoved: { notices = $0 }
        )

        await viewModel.start()

        #expect(notices.map(\.familyName) == ["콩이네"])
        #expect(destination == nil)
    }
}

@MainActor
struct FamilyFlowTests {
    private let kongine = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: [])

    @Test("가족 시작에서 새 가족과 참여는 경로에 쌓는다 [#18 AC-2]")
    func startFromFamilyStart() {
        let flow = AppFlow(phase: .familyStart)

        flow.startFamily(.create)
        #expect(flow.familyPath == [.familyName])

        flow.startFamily(.join)
        #expect(flow.familyPath == [.joinCode])
        #expect(flow.familyCover == nil)
    }

    @Test("탭 화면에서는 시트를 닫고 덮어 연다. 첫 화면에서 뒤로 가면 닫힌다 [#18 AC-35]")
    func startFromMain() {
        let flow = AppFlow()
        flow.enterFamily(kongine)
        flow.showsFamilySwitch = true

        flow.startFamily(.join)
        #expect(!flow.showsFamilySwitch)
        #expect(flow.familyCover == .join)
        #expect(flow.familyPath.isEmpty)

        flow.closeFamilyCover()
        #expect(flow.familyCover == nil)
        #expect(flow.phase == .main)
    }

    @Test("가족을 만들면 경로를 비우고 반려동물 등록을 경로 밖에서 연다 [#18 AC-8, spec #18 AI가 정한 것]")
    func created() {
        let flow = AppFlow(phase: .familyStart)
        flow.startFamily(.create)

        flow.familyCreated(kongine)

        #expect(flow.familyPath.isEmpty)
        #expect(flow.petSetupFamily == kongine)
    }

    @Test("참여 확인에서 거절되면 초대 코드 화면으로 돌아가 거절을 넘긴다 [#18 AC-30]")
    func rejectJoin() {
        let flow = AppFlow(phase: .familyStart)
        flow.startFamily(.join)
        flow.showJoinConfirm(InviteCheck(familyId: ID.parents, familyName: "본가", joined: false), code: Code.parents)

        flow.rejectJoin(.banned)

        #expect(flow.familyPath == [.joinCode])
        #expect(flow.consumeJoinRejection() == .banned)
        #expect(flow.consumeJoinRejection() == nil)
    }

    @Test("가족에 들어가면 흐름을 모두 닫고 그 가족의 탭 화면과 토스트다 [#18 AC-28]")
    func enter() {
        let flow = AppFlow()
        flow.enterFamily(kongine)
        flow.startFamily(.join)

        flow.joined(kongine)

        #expect(flow.phase == .main)
        #expect(flow.currentFamily == kongine)
        #expect(flow.familyCover == nil)
        #expect(flow.consumeToast() == "콩이네에 참여했어요")
    }

    @Test("B7에서 연 가족 만들기가 끝나기 전에 흐름이 닫혀도, 끝나면 반려동물 등록을 다시 연다 [#18 AC-35]")
    func createdAfterCoverClosed() {
        let flow = AppFlow()
        flow.enterFamily(kongine)
        flow.startFamily(.create)
        flow.closeFamilyCover()

        flow.familyCreated(Family(id: "family-new", name: "우리 가족", leaderId: ID.taepung, members: []))

        #expect(flow.familyCover == .create)
        #expect(flow.petSetupFamily?.name == "우리 가족")

        flow.startFamily(.join)
        #expect(flow.petSetupFamily == nil)
        #expect(flow.familyCover == .join)
    }

    @Test("참여 확인에서 뒤로 가면 초대 코드 화면이다 [#18 AC-29]")
    func backFromConfirm() {
        let flow = AppFlow(phase: .familyStart)
        flow.startFamily(.join)
        flow.showJoinConfirm(InviteCheck(familyId: ID.parents, familyName: "본가", joined: false), code: Code.parents)

        flow.popFamilyRoute()

        #expect(flow.familyPath == [.joinCode])
    }

    @Test("안내를 모두 확인하고 가족이 없으면 가족 시작이다 [#18 AC-32]")
    func finishNotices() {
        let flow = AppFlow()
        flow.showRemovalNotices([RemovalNotice(familyId: ID.family, familyName: "콩이네")])
        #expect(flow.phase == .kicked)

        flow.finishRemovalNotices(next: nil)

        #expect(flow.phase == .familyStart)
        #expect(flow.removalNotices.isEmpty)
    }
}

struct FamilyRouteTests {
    @Test("참여 확인 경로의 설명 문자열에 초대 코드와 가족 이름을 남기지 않는다 [#18 AC-38]")
    func redacted() {
        let route = FamilyRoute.joinConfirm(
            InviteCheck(familyId: MockData.ID.parents, familyName: "본가", joined: false),
            code: "KG4A2P"
        )

        let text = String(describing: route)
        #expect(!text.contains("KG4A2P"))
        #expect(!text.contains("본가"))
    }
}
