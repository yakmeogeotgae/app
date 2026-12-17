import Testing
@testable import Yakmeogeotgae

@MainActor
struct LatestLoadTests {
    @Test("앞 불러오기가 밀리면 늦게 시작한 불러오기의 결과를 돌려준다", arguments: [true, false])
    func supersededFollowsLatest(result: Bool) async {
        let loads = LatestLoad()
        let first = Gate()
        let second = Gate()
        let older = Task { await loads.run { _ in
            try? await first.wait()
            return false
        } }
        await Task.yield()
        let newer = Task { await loads.run { _ in
            try? await second.wait()
            return result
        } }
        await Task.yield()

        first.open()
        await Task.yield()
        second.open()

        #expect(await older.value == result)
        #expect(await newer.value == result)
    }

    @Test("늦게 시작한 불러오기가 먼저 끝나도 앞 불러오기가 그 결과를 돌려준다")
    func latestFinishesFirst() async {
        let loads = LatestLoad()
        let first = Gate()
        let older = Task { await loads.run { _ in
            try? await first.wait()
            return false
        } }
        await Task.yield()

        let newer = await loads.run { _ in true }
        first.open()

        #expect(newer)
        #expect(await older.value)
    }

    @Test("앞 것이 끝나기 전에 또 시작하면 마지막에 시작한 것의 결과를 돌려준다")
    func thirdLoadWins() async {
        let loads = LatestLoad()
        let first = Gate()
        let third = Gate()
        let older = Task { await loads.run { _ in
            try? await first.wait()
            return false
        } }
        await Task.yield()
        _ = await loads.run { _ in true }
        let newest = Task { await loads.run { _ in
            try? await third.wait()
            return false
        } }
        await Task.yield()

        first.open()
        await Task.yield()
        third.open()

        #expect(await newest.value == false)
        #expect(await older.value == false)
    }
}
