import SwiftUI
#if canImport(UIKit)
    import UIKit
#endif

public extension View {
    /// 당겨서 새로고침(12-motion M10). 제스처와 임계점 햅틱은 시스템 것을 쓰고, 표시는 마스코트를 그린다.
    /// 불러오는 동안 마스코트가 ±8° 흔들리고, 성공하면 `방금 새로 불러왔어요`를 1초 보인 뒤 목록이 돌아온다.
    /// `ScrollView`에 붙인다. `action`은 새로 불러왔으면 참을 돌려준다.
    func mascotRefreshable(_ action: @escaping @MainActor () async -> Bool) -> some View {
        modifier(MascotRefreshModifier(action: action))
    }
}

/// 시스템 새로고침 표시를 숨긴다. 첫 화면이 생기기 전에 앱이 한 번 부른다.
@MainActor
public enum MascotRefresh {
    public static func hideSystemIndicator() {
        #if canImport(UIKit) && !os(watchOS)
            UIRefreshControl.appearance().tintColor = .clear
        #endif
    }
}

/// 새로고침 표시의 상태
enum MascotRefreshState: Equatable {
    case idle
    case loading
    case done

    /// 불러오기가 끝난 뒤의 상태. 실패하면 문구 없이 돌아간다
    static func finished(success: Bool) -> MascotRefreshState {
        success ? .done : .idle
    }
}

private struct MascotRefreshModifier: ViewModifier {
    let action: @MainActor () async -> Bool
    @State private var state = MascotRefreshState.idle
    @State private var refreshTask: Task<Void, Never>?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        content
            // SwiftUI는 새로고침 중에 화면이 다시 그려지면 이 작업을 취소한다. 안쪽 작업은 끝까지 가고,
            // 바깥은 끝날 때까지 기다려 목록을 내려 둔다.
            .refreshable {
                let task = Task { await refresh() } // lint: task-ok 화면이 다시 그려져도 새로고침은 끝나야 한다
                refreshTask = task
                await task.value
            }
            // 화면을 떠나면 취소한다. 늦게 끝난 불러오기가 화면 밖에서 타이머를 켜지 않는다
            .onDisappear { refreshTask?.cancel() }
            .overlay(alignment: .top) {
                indicator
                    .frame(maxWidth: .infinity, minHeight: ComponentSize.refreshGap)
                    .allowsHitTesting(false)
                    .animation(Motion.resolve(Motion.enter(Motion.fast), reduceMotion: reduceMotion), value: state)
            }
    }

    private func refresh() async {
        state = .loading
        let success = await action()
        state = .finished(success: success)
        if state == .done {
            AccessibilityNotification.Announcement(DesignText.refreshDone).post()
            try? await Task.sleep(for: .seconds(ComponentMotion.refreshDone))
        }
        state = .idle
    }

    @ViewBuilder
    private var indicator: some View {
        switch state {
        case .idle:
            EmptyView()
        case .loading:
            SwayingMascot(sways: MotionRule.moves(reduceMotion: reduceMotion))
                .transition(.opacity)
        case .done:
            Text(DesignText.refreshDone)
                .appFont(AppFont.waitNote)
                .foregroundStyle(AppColor.hint)
                .accessibilityIdentifier("RefreshDone")
                .transition(.opacity)
        }
    }
}

private struct SwayingMascot: View {
    let sways: Bool

    var body: some View {
        let mascot = Mascot(.happy, size: ComponentSize.refreshMascot, sticker: true, shadow: false)
            .accessibilityHidden(true)
        if sways {
            mascot.phaseAnimator([-ComponentMotion.refreshSway, ComponentMotion.refreshSway]) { view, angle in
                view.rotationEffect(.degrees(angle))
            } animation: { _ in
                .easeInOut(duration: Motion.normal)
            }
        } else {
            mascot
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        RefreshPreview()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        RefreshPreview()
            .preferredColorScheme(.dark)
    }

    /// 당기면 1초 흔들리고 문구가 보인다
    private struct RefreshPreview: View {
        var body: some View {
            ScrollView {
                Text(DesignText.refreshDone)
                    .appFont(AppFont.sub14)
                    .frame(maxWidth: .infinity)
                    .padding(Space.screen)
            }
            .background(AppColor.page)
            .mascotRefreshable {
                try? await Task.sleep(for: .seconds(1))
                return true
            }
        }
    }
#endif
