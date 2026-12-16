import Foundation
import Testing
@testable import YakCore

struct HistoryRepositoryTests {
    private typealias ID = MockData.ID

    private let api = MockApiClient(clock: FixedClock(MockData.designTime))
    private let today = LocalDate(MockData.designTime)
    private let december = YearMonth(year: 2026, month: 12)

    private func marks(petId: String? = nil) async throws -> [String] {
        try await api.doseMarks(familyId: ID.family, month: december, petId: petId)
            .map { "\($0.date.day) \($0.mark.rawValue)" }
    }

    @Test("놓침이 하나라도 있으면 놓침, 모두 기록했으면 완료다 [#31 AC-3, DOSE-10]")
    func dayMarks() async throws {
        #expect(try await marks() == ["1 COMPLETED", "2 MISSED", "3 COMPLETED", "4 MISSED"])
    }

    @Test("놓침이 없고 아직 먹이지 않은 복용이 있는 날은 표시가 없다 [#31 AC-3, spec 168 AC-5]")
    func pendingDayHasNoMark() async throws {
        #expect(try await marks(petId: ID.bori) == ["1 COMPLETED", "2 COMPLETED", "3 COMPLETED", "4 MISSED"])
        // 콩이의 오늘은 오후 8시와 10시가 남아 있다
        #expect(try await marks(petId: ID.kongi) == ["1 COMPLETED", "2 MISSED", "3 COMPLETED"])
    }

    @Test("그 가족에 없는 반려동물의 표시는 찾을 수 없다 [spec 168 AC-14]")
    func unknownPet() async {
        await #expect(throws: ApiError.notFound) {
            _ = try await api.doseMarks(familyId: ID.family, month: december, petId: ID.nabi)
        }
    }

    @Test("고른 날이 없으면 복용 없이 표시만 읽는다 [#31 AC-6]")
    func noDate() async throws {
        let family = try #require(await api.families().first { $0.id == ID.family })

        let snapshot = try await HistoryRepository(api: api)
            .load(family: family, month: december.adding(months: 1), date: nil, petId: nil, today: today)

        #expect(snapshot.marks.isEmpty)
        #expect(snapshot.day.doses.isEmpty)
    }

    @Test("달은 해를 넘어 더하고 뺀다")
    func monthArithmetic() {
        #expect(december.adding(months: 1) == YearMonth(year: 2027, month: 1))
        #expect(YearMonth(year: 2027, month: 1).adding(months: -1) == december)
        #expect(december.leadingBlanks == 2)
        #expect(december.lastDay.day == 31)
        #expect(december.description == "2026-12")
    }
}
