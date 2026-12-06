import Foundation
import Testing
@testable import YakCore

struct FamilyOverviewTests {
    private typealias ID = MockData.ID
    private let today = LocalDate(DesignTime.now)

    private func repository(_ api: MockApiClient) -> FamilyRepository {
        FamilyRepository(api: api, lastFamilyStore: InMemoryLastFamilyStore())
    }

    @Test("가족장 태풍의 가족 탭에는 코드, 구성원 4명, 반려동물 둘과 약 수, 별 1마리, 내보낸 사람 1명이 있다 [#33 AC-2·AC-11·AC-17·AC-20]")
    func leaderOverview() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let overview = try await repository(api).overview(familyId: ID.family, today: today)

        #expect(overview.meId == ID.taepung)
        #expect(overview.isLeader)
        #expect(overview.leaderNickname == "태풍")
        #expect(overview.invite?.code == MockData.Code.kongine)
        #expect(overview.members.map(\.nickname) == ["태풍", "누나", "엄마", "아빠"])
        #expect(overview.pets.map(\.pet.name) == ["콩이", "보리"])
        #expect(overview.pets.map(\.medicationCount) == [3, 2])
        #expect(overview.starredCount == 1)
        #expect(overview.bannedCount == 1)
    }

    @Test("가족장이 아닌 엄마는 코드와 내보낸 사람 없이 가족 탭을 본다 [#33 AC-10, FAM-9]")
    func memberOverview() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: ID.mom)

        let overview = try await repository(api).overview(familyId: ID.family, today: today)

        #expect(!overview.isLeader)
        #expect(overview.leaderNickname == "태풍")
        #expect(overview.invite == nil)
        #expect(overview.bannedCount == 0)
    }

    @Test("구성원은 가족장이 첫 줄이고 나머지는 서버 순서다 [#33 AC-11, FAM-20]")
    func leaderFirst() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: ID.taepung)

        let overview = try await repository(api).overview(familyId: ID.studio, today: today)

        #expect(overview.members.map(\.nickname) == ["엄마", "태풍"])
        #expect(overview.members.first?.leader == true)
    }

    @Test("약 수는 끝나지 않았고 끝나는 날이 오늘이나 뒤인 처방만 센다 [#33 AC-17]")
    func medicationCount() {
        func rx(_ id: String, endDate: LocalDate?, endedAt: Date? = nil, pet: String = ID.kongi) -> Prescription {
            Prescription(
                id: id, petId: pet, medicationId: ID.heart, repeat: .daily, times: [],
                startDate: today.adding(days: -10), endDate: endDate, endedAt: endedAt
            )
        }
        let prescriptions = [
            rx("open", endDate: nil),
            rx("today", endDate: today),
            rx("yesterday", endDate: today.adding(days: -1)),
            rx("ended", endDate: nil, endedAt: DesignTime.now),
            rx("other", endDate: nil, pet: ID.bori),
        ]

        #expect(FamilyOverview.medicationCount(of: ID.kongi, in: prescriptions, today: today) == 2)
    }

    @Test("새 가족은 혼자이고 코드와 반려동물이 없다 [#33 AC-5·AC-18]")
    func freshFamily() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        await api.simulateFreshFamily()

        let overview = try await repository(api).overview(familyId: ID.family, today: today)

        #expect(overview.members.count == 1)
        #expect(overview.invite == nil)
        #expect(overview.pets.isEmpty)
        #expect(overview.starredCount == 0)
    }

    @Test("관리 요청의 403·404·5xx는 AppError로 바꾼다 [#33 AC-16]")
    func errors() async {
        let member = repository(MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: ID.mom))
        await #expect(throws: AppError.forbidden) { try await member.remove(familyId: ID.family, memberId: ID.dad) }

        let leader = repository(MockApiClient(clock: FixedClock(DesignTime.now)))
        await #expect(throws: AppError.notFound) { try await leader.unban(familyId: ID.family, memberId: ID.dad) }

        let failing = repository(MockApiClient(clock: FixedClock(DesignTime.now), failure: ApiError.server))
        await #expect(throws: AppError.server) { try await failing.createInvite(familyId: ID.family) }
        await #expect(throws: AppError.server) { try await failing.bans(familyId: ID.family) }
    }
}
