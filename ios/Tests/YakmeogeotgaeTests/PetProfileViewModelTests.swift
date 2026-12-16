import Testing
@testable import YakCore
@testable import Yakmeogeotgae

@MainActor
struct PetProfileViewModelTests {
    private typealias ID = MockData.ID

    private final class Exits {
        var messages: [String?] = []
    }

    private let family = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: [])

    private func viewModel(
        _ petId: String = ID.kongi,
        api: MockApiClient,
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
}
