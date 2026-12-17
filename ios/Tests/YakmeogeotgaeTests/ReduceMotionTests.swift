import SwiftUI
import Testing
import UIKit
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
}

@MainActor
private final class Stage {
    private let window: UIWindow
    private let size = CGSize(width: 300, height: 300)

    init(_ view: some View, reduceMotion: Bool) throws {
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
