import SwiftUI

/// 토스트 오른쪽의 행동 글자. 되돌리기면 토스트가 5초 보인다.
public struct AppToastAction {
    public let title: String
    public let isUndo: Bool
    public let handler: () -> Void

    public init(title: String, isUndo: Bool = false, handler: @escaping () -> Void) {
        self.title = title
        self.isUndo = isUndo
        self.handler = handler
    }
}

/// 토스트 하나
public struct AppToastItem: Identifiable {
    public let id = UUID()
    public let icon: AppIcon
    public let message: String
    public let action: AppToastAction?

    public init(icon: AppIcon, message: String, action: AppToastAction? = nil) {
        self.icon = icon
        self.message = message
        self.action = action
    }

    /// 3초, 되돌리기가 있으면 5초 (10-exceptions-and-copy.md 0절)
    public var duration: Duration {
        .seconds(action?.isUndo == true ? Motion.undoWindow : ComponentMotion.toastDuration)
    }

    /// 나타날 때 VoiceOver가 읽을 문장. 행동이 있으면 뒤에 붙인다.
    var accessibilityAnnouncement: String {
        guard let action else { return message }
        return "\(message), \(action.title)"
    }
}

/// 앱의 토스트 하나를 든다. 새 토스트가 오면 앞 토스트를 바로 바꾼다(12-motion "시트·다이얼로그·토스트").
@MainActor
@Observable
public final class ToastCenter {
    public private(set) var current: AppToastItem?
    @ObservationIgnored var timerTask: Task<Void, Never>?
    @ObservationIgnored private let sleep: @Sendable (Duration) async throws -> Void

    public init(sleep: @escaping @Sendable (Duration) async throws -> Void = { try await Task.sleep(for: $0) }) {
        self.sleep = sleep
    }

    public func show(_ item: AppToastItem) {
        timerTask?.cancel()
        current = item
        let id = item.id
        let duration = item.duration
        let sleep = sleep
        timerTask = Task { [weak self] in
            do {
                try await sleep(duration)
            } catch {
                // 취소됐거나 기다리지 못했으면 이 토스트는 다음 토스트나 행동이 닫는다.
                return
            }
            self?.expire(id: id)
        }
    }

    public func dismiss() {
        timerTask?.cancel()
        timerTask = nil
        current = nil
    }

    /// 행동 글자를 눌렀을 때: 닫고 행동을 부른다.
    /// 새 토스트로 바뀌어 내려가는 중인 토스트(`id`가 지금 것이 아님)의 누름은 버린다. Android `performAction(id)`와 같다.
    public func performAction(id: UUID) {
        guard let item = current, item.id == id else { return }
        dismiss()
        item.action?.handler()
    }

    /// 그 토스트의 시간이 다 됐을 때. 이미 바뀐 토스트는 닫지 않는다.
    func expire(id: UUID) {
        guard current?.id == id else { return }
        current = nil
    }
}

public extension View {
    /// 토스트를 띄울 자리 (14-components.md 7절). 화면 아래 끝에서 `bottomOffset`(104, 탭 바 위) 위에 띄운다.
    /// `center`를 환경에도 넣어 아래 화면이 `@Environment(ToastCenter.self)`로 쓴다.
    func toastHost(_ center: ToastCenter, bottomOffset: CGFloat = Size.toastAboveTabBar) -> some View {
        modifier(ToastHostModifier(center: center, bottomOffset: bottomOffset))
    }
}

private struct ToastHostModifier: ViewModifier {
    let center: ToastCenter
    let bottomOffset: CGFloat
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        content
            .environment(center)
            .overlay(alignment: .bottom) {
                ZStack {
                    if let item = center.current {
                        AppToast(item: item) { center.performAction(id: item.id) }
                            .id(item.id)
                            .accessibilityIdentifier("AppToast")
                            .transition(AppEntrance.toast(reduceMotion: reduceMotion).transition)
                    }
                }
                .padding(.horizontal, Space.s16)
                .padding(.bottom, bottomOffset)
                // 104는 화면 아래 끝에서 잰다(시안 H2-DoseDone). 홈 인디케이터의 안전 영역을 더하지 않는다.
                .ignoresSafeArea(.container, edges: .bottom)
                .animation(Motion.resolve(Motion.spring, reduceMotion: reduceMotion), value: center.current?.id)
            }
            .onChange(of: center.current?.id) { _, id in
                // VoiceOver 사용자도 토스트와 행동(되돌리기)을 알 수 있게 읽어 준다.
                guard id != nil, let item = center.current else { return }
                AccessibilityNotification.Announcement(item.accessibilityAnnouncement).post()
            }
    }
}

/// 토스트 한 장. toast 바탕, 모서리 16, 안쪽 14×16, 아이콘 18 + 14/700, 오른쪽 행동(accent).
/// 되돌리기가 있으면 아래 막대가 5초에 걸쳐 줄어든다.
struct AppToast: View {
    let item: AppToastItem
    let onAction: () -> Void
    @State private var remaining: CGFloat = 1

    var body: some View {
        HStack(spacing: Space.s12) {
            item.icon.image(size: Size.iconButton)
                .accessibilityHidden(true)
            Text(item.message)
                .appFont(AppFont.toast)
                .frame(maxWidth: .infinity, alignment: .leading)
            if let action = item.action {
                Button(action: onAction) {
                    Text(action.title)
                        .appFont(AppFont.toast)
                        .foregroundStyle(AppColor.accent)
                        .touchArea(visibleHeight: AppFont.toast.size)
                }
                .buttonStyle(PressScaleStyle())
            }
        }
        .foregroundStyle(AppColor.toastText)
        .padding(ComponentInset.toast)
        .background(AppColor.toast, in: shape)
        .overlay(alignment: .bottomLeading) {
            if item.action?.isUndo == true {
                GeometryReader { proxy in
                    Rectangle()
                        .fill(AppColor.accent)
                        .frame(width: proxy.size.width * remaining, height: ComponentSize.toastUndoBar)
                        .frame(maxHeight: .infinity, alignment: .bottom)
                }
                .clipShape(shape)
                .accessibilityHidden(true)
                .onAppear {
                    withAnimation(.linear(duration: Motion.undoWindow)) { remaining = 0 }
                }
            }
        }
        .compositingGroup() // 그림자를 바깥 모양에만 한 번 그린다(글자마다 번지지 않게).
        .appShadow()
        .accessibilityElement(children: .contain)
    }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: Radius.button, style: .continuous)
    }
}

#Preview("화이트") {
    ToastPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    ToastPreview()
        .preferredColorScheme(.dark)
}

private struct ToastPreview: View {
    @State private var center = ToastCenter()
    var body: some View {
        AppButton("토스트") {
            center.show(AppToastItem(
                icon: .check,
                message: "콩이 심장약을 먹였어요. 가족에게 알렸어요",
                action: AppToastAction(title: "되돌리기", isUndo: true) {}
            ))
        }
        .padding(Space.screen)
        .frame(maxHeight: .infinity)
        .background(AppColor.page)
        .toastHost(center)
    }
}
