import SwiftUI
import Testing
import UIKit
@testable import YakCore
@testable import YakDesign
@testable import Yakmeogeotgae

/// 동작 줄이기를 켠 부품에 움직임이 없는지 창에 띄워 프레임마다 그려 본다(.claude/rules/testing.md "동작 줄이기", #135).
/// 꺼진 쪽을 같이 봐서 이 방법이 움직임을 잡는다는 것을 확인한다.
@MainActor
@Suite(.serialized, .timeLimit(.minutes(1)))
struct ReduceMotionTests {
    // MARK: - 완료 효과

    @Test("동작 줄이기면 발도장을 찍지 않는다 [#135]")
    func pawBurstStill() async throws {
        #expect(try await pawBurstMoves(reduceMotion: true) == false)
    }

    @Test("발도장은 trigger가 바뀌면 찍힌다 [#135]")
    func pawBurstAnimates() async throws {
        #expect(try await pawBurstMoves(reduceMotion: false))
    }

    private func pawBurstMoves(reduceMotion: Bool) async throws -> Bool {
        try await changesAfterTrigger(reduceMotion: reduceMotion) {
            PawBurst(trigger: $0).frame(width: 120, height: 60)
        }
    }

    @Test("동작 줄이기면 마스코트를 그리지 않는다 [#135]")
    func doneMascotPopStill() async throws {
        #expect(try await doneMascotPopMoves(reduceMotion: true) == false)
    }

    @Test("마스코트는 trigger가 바뀌면 튀어나온다 [#135]")
    func doneMascotPopAnimates() async throws {
        #expect(try await doneMascotPopMoves(reduceMotion: false))
    }

    private func doneMascotPopMoves(reduceMotion: Bool) async throws -> Bool {
        try await changesAfterTrigger(reduceMotion: reduceMotion) { DoneMascotPop(trigger: $0) }
    }

    @Test("동작 줄이기면 완료 효과가 와도 복용 줄이 그대로다 [#135]")
    func doseRowStill() async throws {
        #expect(try await doseRowMoves(reduceMotion: true) == false)
    }

    @Test("복용 줄은 완료 효과가 오면 반짝인다 [#135]")
    func doseRowAnimates() async throws {
        #expect(try await doseRowMoves(reduceMotion: false))
    }

    private func doseRowMoves(reduceMotion: Bool) async throws -> Bool {
        try await changesAfterTrigger(reduceMotion: reduceMotion) { count in
            DoseRow(
                dose: DoseRowItem(
                    id: "1", petIcon: .dog1, petName: "콩이", medicineName: "심장약 0.5정",
                    timeText: "오후 8:00",
                    // 먹임 줄이어야 체크를 긋는 분기까지 본다
                    state: .done(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09")
                ),
                effect: count == 0 ? nil : DoseRowEffect(id: count, kind: .paw)
            )
        }
    }

    /// trigger를 올린 뒤 처음 화면과 다른 장이 있었는지
    private func changesAfterTrigger(
        reduceMotion: Bool,
        @ViewBuilder content: @escaping (Int) -> some View
    ) async throws -> Bool {
        let model = Model()
        let stage = try Stage(Effect(model: model, content: content), reduceMotion: reduceMotion)
        let rest = try await stage.settled()

        model.count += 1

        return try await stage.frames(30).contains { $0 != rest }
    }

    // MARK: - 반복

    @Test("동작 줄이기면 뼈대가 멈춰 있다 [#135]")
    func skeletonListStill() async throws {
        #expect(try await skeletonListMoves(reduceMotion: true) == false)
    }

    @Test("뼈대는 옅어졌다 짙어진다 [#135]")
    func skeletonListAnimates() async throws {
        #expect(try await skeletonListMoves(reduceMotion: false))
    }

    private func skeletonListMoves(reduceMotion: Bool) async throws -> Bool {
        let stage = try Stage(SkeletonList(), reduceMotion: reduceMotion)
        let blank = try await stage.settled()
        // 0.3초 뒤에 뼈대가 나온다
        try await stage.wait { $0 != blank }
        _ = try await stage.frames(3)

        return try await Set(stage.frames(30)).count > 1
    }

    @Test("동작 줄이기면 새로고침 마스코트가 멈춰 있다 [#135]")
    func mascotRefreshStill() async throws {
        #expect(try await mascotRefreshMoves(reduceMotion: true) == false)
    }

    @Test("새로고침 마스코트는 흔들린다 [#135]")
    func mascotRefreshAnimates() async throws {
        #expect(try await mascotRefreshMoves(reduceMotion: false))
    }

    private func mascotRefreshMoves(reduceMotion: Bool) async throws -> Bool {
        MascotRefresh.hideSystemIndicator()
        let (hold, release) = AsyncStream<Void>.makeStream()
        let list = ScrollView { Color.white.frame(height: 10) }
            .mascotRefreshable {
                for await _ in hold {}
                return false
            }
        let stage = try Stage(list, reduceMotion: reduceMotion)
        defer { release.finish() }
        let rest = try await stage.settled()

        let control = try #require(stage.refreshControl)
        control.beginRefreshing()
        control.sendActions(for: .valueChanged)
        try await stage.wait { $0 != rest }
        // 표시가 다 나타나고 목록이 자리를 잡을 때까지 기다린다
        _ = try await stage.frames(45)

        return try await Set(stage.frames(30)).count > 1
    }

    // MARK: - 나타나기

    @Test("동작 줄이기면 AppEntrance의 시트는 제자리에서 나타난다 [#135]")
    func sheetEntranceStill() async throws {
        #expect(try await sheetEntranceMoves(reduceMotion: true) == false)
    }

    @Test("AppEntrance의 시트는 아래에서 올라온다 [#135]")
    func sheetEntranceAnimates() async throws {
        #expect(try await sheetEntranceMoves(reduceMotion: false))
    }

    private func sheetEntranceMoves(reduceMotion: Bool) async throws -> Bool {
        try await movesWhileAppearing(reduceMotion: reduceMotion) {
            box.transition(AppEntrance.sheet(reduceMotion: $0).transition)
        }
    }

    @Test("동작 줄이기면 AppEntrance의 토스트는 제자리에서 나타난다 [#135]")
    func toastEntranceStill() async throws {
        #expect(try await toastEntranceMoves(reduceMotion: true) == false)
    }

    @Test("AppEntrance의 토스트는 아래에서 올라온다 [#135]")
    func toastEntranceAnimates() async throws {
        #expect(try await toastEntranceMoves(reduceMotion: false))
    }

    private func toastEntranceMoves(reduceMotion: Bool) async throws -> Bool {
        try await movesWhileAppearing(reduceMotion: reduceMotion) {
            box.transition(AppEntrance.toast(reduceMotion: $0).transition)
        }
    }

    @Test("동작 줄이기면 TodayScreen의 놓침 배너는 제자리에서 나타난다 [#135]")
    func bannerEntranceStill() async throws {
        #expect(try await bannerEntranceMoves(reduceMotion: true) == false)
    }

    @Test("TodayScreen의 놓침 배너는 위에서 내려온다 [#135]")
    func bannerEntranceAnimates() async throws {
        #expect(try await bannerEntranceMoves(reduceMotion: false))
    }

    private func bannerEntranceMoves(reduceMotion: Bool) async throws -> Bool {
        try await movesWhileAppearing(reduceMotion: reduceMotion) { _ in
            MissedBanner(text: "놓친 약이 있어요")
        }
    }

    @Test("동작 줄이기면 AppEntrance의 다이얼로그는 크기 변화 없이 나타난다 [#135]")
    func dialogEntranceStill() async throws {
        #expect(try await dialogEntranceMoves(reduceMotion: true) == false)
    }

    @Test("AppEntrance의 다이얼로그는 커지며 나타난다 [#135]")
    func dialogEntranceAnimates() async throws {
        #expect(try await dialogEntranceMoves(reduceMotion: false))
    }

    private func dialogEntranceMoves(reduceMotion: Bool) async throws -> Bool {
        try await movesWhileAppearing(reduceMotion: reduceMotion) {
            box.transition(AppEntrance.dialog(reduceMotion: $0).transition)
        }
    }

    @Test("동작 줄이기면 시트를 끌었다 놓아도 SheetDrag가 움직임 없이 되돌린다 [#135]")
    func sheetReturnStill() {
        #expect(SheetDrag.returnAnimation(reduceMotion: true) == nil)
        #expect(SheetDrag.returnAnimation(reduceMotion: false) == Motion.spring)
    }

    // MARK: - 오늘 목록

    @Test("동작 줄이기면 TodayList의 놓침 배너가 생기고 빠질 때 남은 줄이 미끄러지지 않는다 [#154]", arguments: [false, true])
    func todayListStill(removing: Bool) async throws {
        #expect(try await todayListChange(reduceMotion: true, removing: removing).slides == false)
    }

    @Test("TodayList는 놓침 배너가 생기고 빠질 때 남은 줄이 옮겨 간다 [#154]", arguments: [false, true])
    func todayListSlides(removing: Bool) async throws {
        #expect(try await todayListChange(reduceMotion: false, removing: removing).slides)
    }

    @Test("동작 줄이기여도 TodayList의 놓침 배너는 페이드로 바뀐다 [#154]", arguments: [false, true])
    func todayListFades(removing: Bool) async throws {
        #expect(try await todayListChange(reduceMotion: true, removing: removing).fades)
    }

    /// 놓침 직전(8:59)과 직후(9:01) 사이를 바꾸며 그린다.
    private func todayListChange(reduceMotion: Bool, removing: Bool) async throws -> (slides: Bool, fades: Bool) {
        let (snapshot, before) = try await missedSnapshot()
        let after = LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(hour: 9, minute: 1))
        let contents = [TodayContent(snapshot: snapshot, now: before), TodayContent(snapshot: snapshot, now: after)]
        return try await todayListChange(removing ? contents.reversed() : contents, reduceMotion: reduceMotion)
    }

    private func missedSnapshot() async throws -> (TodaySnapshot, Date) {
        let now = LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(hour: 8, minute: 59))
        let api = MockApiClient(clock: FixedClock(now), currentMemberId: MockData.ID.taepung, scenario: .missed)
        let family = try #require(try await api.families().first { $0.id == MockData.ID.family })
        return try await (TodayRepository(api: api).load(family: family, now: now), now)
    }

    /// 첫 내용에서 둘째 내용으로 바꾼다. 페이드는 목록 위쪽 30pt에서 본다.
    private func todayListChange(
        _ contents: [TodayContent],
        reduceMotion: Bool
    ) async throws -> (slides: Bool, fades: Bool) {
        let model = Model()
        let view = Effect(model: model) { count in
            TodayList(
                content: contents[count], celebration: nil, onGive: { _ in }, onRowTap: { _ in },
                onNudge: { _ in }, onAddMedication: {}, onRegisterPet: {}
            )
            .frame(maxHeight: .infinity, alignment: .top)
        }
        // 맨 아랫줄까지 들어오는 높이
        let stage = try Stage(view, reduceMotion: reduceMotion, size: CGSize(width: 390, height: 1200))
        let rest = try await stage.settled()
        #expect(try #require(rest.lastInkRow) < 1199)

        model.count = 1

        return try await change(stage.frames(30), from: rest) { $0.top(30) }
    }

    @Test("동작 줄이기면 TodayList의 묶음이 빠질 때 남은 줄은 바로 옮겨 가고 묶음은 페이드한다 [#154]")
    func todayListGroupRemoval() async throws {
        let (full, before) = try await missedSnapshot()
        let first = try #require(full.doses.first).scheduledAt
        let rest = TodaySnapshot(
            day: full.day, doses: full.doses.filter { $0.scheduledAt != first }, tomorrowDoses: full.tomorrowDoses,
            pets: full.pets, medications: full.medications, members: full.members, meId: full.meId
        )

        let change = try await todayListChange(
            [TodayContent(snapshot: full, now: before), TodayContent(snapshot: rest, now: before)],
            reduceMotion: true
        )

        #expect(change.slides == false)
        #expect(change.fades)
    }

    // MARK: - 접힌 줄 펼치기

    @Test("동작 줄이기면 DoneFold를 펼치고 접을 때 아랫줄이 미끄러지지 않고 내용은 페이드한다 [#154]", arguments: [false, true])
    func doneFoldStill(collapsing: Bool) async throws {
        let change = try await doneFoldChange(reduceMotion: true, collapsing: collapsing)

        #expect(change.slides == false)
        #expect(change.fades)
    }

    @Test("DoneFold를 펼치고 접으면 아랫줄이 옮겨 간다 [#154]", arguments: [false, true])
    func doneFoldSlides(collapsing: Bool) async throws {
        #expect(try await doneFoldChange(reduceMotion: false, collapsing: collapsing).slides)
    }

    private func doneFoldChange(reduceMotion: Bool, collapsing: Bool) async throws -> (slides: Bool, fades: Bool) {
        let expansion = DoneFoldExpansion()
        if collapsing {
            expansion.toggle(reduceMotion: true)
        }
        let view = VStack(spacing: 0) {
            DoneFold(title: "다 챙겼어요", detail: "오전 8:00", expansion: expansion) {
                Color.gray.frame(height: 100)
            }
            // 사라지는 내용에 가리지 않게 위에 그린다. 순수한 검정은 이 줄뿐이다
            Color.black.frame(height: 10).zIndex(1)
        }
        .frame(maxHeight: .infinity, alignment: .top)
        let stage = try Stage(view, reduceMotion: reduceMotion)
        let rest = try await stage.settled()

        expansion.toggle(reduceMotion: reduceMotion)

        // 펼친 내용의 가운데 줄
        return try await change(stage.frames(30), from: rest, marker: \.lastBlackRow) { $0.row(100) }
    }

    /// `slides`는 `marker` 줄(기본은 맨 아랫줄)이 중간 자리를 거쳤는지, `fades`는 `part`에 처음과 끝이 아닌 그림이 있었는지다.
    private func change(
        _ frames: [Frame],
        from rest: Frame,
        marker: KeyPath<Frame, Int?> = \.lastInkRow,
        part: (Frame) -> Data
    ) throws -> (slides: Bool, fades: Bool) {
        let last = try #require(frames.last)
        let ends = try [#require(rest[keyPath: marker]), #require(last[keyPath: marker])]
        #expect(ends[0] != ends[1])
        let slides = frames.compactMap { $0[keyPath: marker] }.contains { row in ends.allSatisfy { abs($0 - row) > 2 } }
        return (slides, frames.map(part).contains { $0 != part(rest) && $0 != part(last) })
    }

    // MARK: - 되돌리기 막대

    @Test("동작 줄이기여도 AppToast의 되돌리기 막대는 줄어든다 [#154]")
    func undoBarShrinks() async throws {
        let item = AppToastItem(icon: .check, message: "먹였어요", action: AppToastAction(title: "되돌리기", isUndo: true) {})
        let stage = try Stage(AppToast(item: item) {}, reduceMotion: true)

        let frames = try await stage.frames(30)

        #expect(Set(frames.suffix(20)).count > 2)
    }

    /// 크기 변화까지 보이게 큰 검은 칸
    private var box: some View {
        Color.black.frame(width: 120, height: 200)
    }

    /// 그 칸이 나타나는 동안 위쪽 자리가 옮겨 갔는지
    private func movesWhileAppearing(
        reduceMotion: Bool,
        @ViewBuilder content: @escaping (Bool) -> some View
    ) async throws -> Bool {
        let model = Model()
        let stage = try Stage(Appearing(model: model, content: content), reduceMotion: reduceMotion)
        _ = try await stage.settled()

        model.count += 1

        // 1초 애니메이션을 끝까지 본다
        let tops = try await stage.frames(70).compactMap(\.firstInkRow)
        let first = try #require(tops.min())
        let last = try #require(tops.max())
        // 가장자리가 섞이며 1px 흔들리는 것은 움직임으로 보지 않는다
        return last - first > 2
    }
}

@MainActor
@Observable
private final class Model {
    var count = 0
}

private struct Effect<Content: View>: View {
    let model: Model
    @ViewBuilder let content: (Int) -> Content

    var body: some View {
        content(model.count)
    }
}

private struct Appearing<Content: View>: View {
    let model: Model
    @ViewBuilder let content: (Bool) -> Content
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            if model.count > 0 {
                content(reduceMotion)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        // 느린 CI에서도 중간 장을 잡게 길게 둔다
        .animation(.linear(duration: 1), value: model.count)
    }
}

/// 그린 한 장
private struct Frame: Hashable {
    let width: Int
    let pixels: Data

    /// 흰 바탕이 아닌 첫 줄
    var firstInkRow: Int? {
        pixels.firstIndex { $0 < 255 }.map { ($0 - pixels.startIndex) / (width * 4) }
    }

    /// 위쪽 `rows`줄의 그림
    func top(_ rows: Int) -> Data {
        pixels.prefix(width * 4 * rows)
    }

    /// 위에서 `y`번째 줄의 그림
    func row(_ y: Int) -> Data {
        Data(pixels.dropFirst(width * 4 * y).prefix(width * 4))
    }

    /// 순수한 검정이 있는 마지막 줄
    var lastBlackRow: Int? {
        Array(stride(from: 0, to: pixels.count, by: 4))
            .last { pixels[$0] == 0 && pixels[$0 + 1] == 0 && pixels[$0 + 2] == 0 }
            .map { $0 / (width * 4) }
    }

    /// 흰 바탕이 아닌 마지막 줄
    var lastInkRow: Int? {
        pixels.lastIndex { $0 < 255 }.map { ($0 - pixels.startIndex) / (width * 4) }
    }
}

@MainActor
private final class Stage {
    private let window: UIWindow
    private let size: CGSize

    init(_ view: some View, reduceMotion: Bool, size: CGSize = CGSize(width: 300, height: 300)) throws {
        self.size = size
        let scene = try #require(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let host = UIHostingController(
            rootView: view
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Color.white)
                .environment(\._accessibilityReduceMotion, reduceMotion)
                .environment(\.colorScheme, .light)
                .ignoresSafeArea()
        )
        window = UIWindow(windowScene: scene)
        window.frame = CGRect(origin: .zero, size: size)
        window.rootViewController = host
        window.windowLevel = .alert + 1
        window.isHidden = false
    }

    isolated deinit {
        window.isHidden = true
    }

    var refreshControl: UIRefreshControl? {
        func find(_ view: UIView) -> UIRefreshControl? {
            if let control = view as? UIRefreshControl { return control }
            return view.subviews.lazy.compactMap(find).first
        }
        return find(window)
    }

    private func draw() throws -> Frame {
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let image = UIGraphicsImageRenderer(size: size, format: format).image { _ in
            window.drawHierarchy(in: window.bounds, afterScreenUpdates: true)
        }
        let cgImage = try #require(image.cgImage)
        var pixels = Data(count: cgImage.width * cgImage.height * 4)
        try pixels.withUnsafeMutableBytes { buffer in
            let context = try #require(CGContext(
                data: buffer.baseAddress, width: cgImage.width, height: cgImage.height, bitsPerComponent: 8,
                bytesPerRow: cgImage.width * 4, space: CGColorSpaceCreateDeviceRGB(),
                bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
            ))
            context.draw(cgImage, in: CGRect(x: 0, y: 0, width: cgImage.width, height: cgImage.height))
        }
        return Frame(width: cgImage.width, pixels: pixels)
    }

    /// 화면이 다시 그려질 때마다 한 장씩
    func frames(_ count: Int) async throws -> [Frame] {
        var frames: [Frame] = []
        for _ in 0 ..< count {
            await DisplayFrame.next()
            try frames.append(draw())
        }
        return frames
    }

    /// 처음 뜬 화면. 잇따른 장이 같아질 때까지 기다린다
    func settled() async throws -> Frame {
        var last = try await frames(5)
        for _ in 0 ..< 60 where Set(last).count != 1 {
            last = try await frames(5)
        }
        #expect(Set(last).count == 1)
        return try #require(last.last)
    }

    func wait(until condition: (Frame) -> Bool) async throws {
        for _ in 0 ..< 180 {
            await DisplayFrame.next()
            if try condition(draw()) { return }
        }
        Issue.record("화면이 바뀌지 않았다")
    }
}

/// 다음 화면 갱신까지 기다린다
@MainActor
private final class DisplayFrame: NSObject {
    private var continuation: CheckedContinuation<Void, Never>?

    static func next() async {
        let frame = DisplayFrame()
        await withCheckedContinuation { continuation in
            frame.continuation = continuation
            CADisplayLink(target: frame, selector: #selector(tick)).add(to: .main, forMode: .common)
        }
    }

    @objc private func tick(_ link: CADisplayLink) {
        link.invalidate()
        continuation?.resume()
        continuation = nil
    }
}
