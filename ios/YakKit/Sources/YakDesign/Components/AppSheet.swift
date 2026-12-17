import SwiftUI

public extension View {
    /// 바텀시트 (14-components.md 7절, 12-motion M5). 시스템 시트는 떠 있는 모양이라 직접 그린다.
    /// 화면 너비를 채워 아래에 붙고, sheet 바탕, 위 모서리 28, 손잡이 40×5 line, 안쪽 14·20·34(아래 34는 홈 표시줄 자리 포함).
    /// 0.35초 스프링으로 올라오고, 끌어서 높이의 30% 또는 속도 700 넘게 내리면 0.2초 easeIn으로 닫힌다. 바깥을 누르면 닫힌다.
    /// 동작 줄이기가 켜지면 0.15초 페이드로 열고 닫는다.
    /// 화면 전체를 덮어야 하므로 화면의 가장 바깥(탭 바를 덮는 곳)에 붙인다.
    func appSheet(
        isPresented: Binding<Bool>,
        handleSpacing: CGFloat = Space.s20,
        @ViewBuilder content: @escaping () -> some View
    ) -> some View {
        modifier(AppSheetModifier(isPresented: isPresented, handleSpacing: handleSpacing, sheetContent: content))
    }
}

/// 끌어서 닫을지 정한다 (12-motion M5).
enum SheetDrag {
    /// 닫히는 끌기 비율 (높이의 30%)
    static let dismissRatio: CGFloat = 0.3
    /// 닫히는 튕김 속도 (pt/s)
    static let dismissVelocity: CGFloat = 700

    static func shouldDismiss(translation: CGFloat, velocity: CGFloat, height: CGFloat) -> Bool {
        guard height > 0 else { return false }
        return translation > height * dismissRatio || velocity > dismissVelocity
    }

    /// 닫지 않고 되돌아가는 움직임. 동작 줄이기면 없이 바로 제자리다(12-motion 0절).
    static func returnAnimation(reduceMotion: Bool) -> Animation? {
        reduceMotion ? nil : Motion.spring
    }
}

private struct AppSheetModifier<SheetContent: View>: ViewModifier {
    @Binding var isPresented: Bool
    let handleSpacing: CGFloat
    let sheetContent: () -> SheetContent
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        content
            .overlay {
                ZStack(alignment: .bottom) {
                    if isPresented {
                        AppColor.overlay
                            .ignoresSafeArea()
                            .contentShape(Rectangle())
                            .onTapGesture { isPresented = false }
                            .accessibilityHidden(true)
                            .transition(.opacity)
                        AppSheetPanel(isPresented: $isPresented, handleSpacing: handleSpacing, content: sheetContent)
                            .transition(AppEntrance.sheet(reduceMotion: reduceMotion).transition)
                            .zIndex(1)
                    }
                }
                .animation(animation, value: isPresented)
            }
    }

    private var animation: Animation {
        Motion.resolve(
            isPresented ? .spring(duration: Motion.sheet) : Motion.exit(Motion.fast),
            reduceMotion: reduceMotion
        )
    }
}

private struct AppSheetPanel<Content: View>: View {
    @Binding var isPresented: Bool
    /// 손잡이와 내용 사이. 복용 시트는 12다(R0, R2)
    let handleSpacing: CGFloat
    let content: () -> Content
    @State private var dragOffset: CGFloat = 0
    @State private var height: CGFloat = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var shape: UnevenRoundedRectangle {
        UnevenRoundedRectangle(topLeadingRadius: Radius.sheet, topTrailingRadius: Radius.sheet, style: .continuous)
    }

    var body: some View {
        VStack(spacing: 0) {
            Capsule()
                .fill(AppColor.line)
                .frame(width: Size.sheetHandle.width, height: Size.sheetHandle.height)
                .frame(maxWidth: .infinity)
                .padding(.bottom, handleSpacing)
                .accessibilityHidden(true)
            content()
        }
        .padding(ComponentInset.sheet)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            shape
                .fill(AppColor.sheet)
                .ignoresSafeArea(.container, edges: .bottom)
        }
        .compositingGroup()
        .appShadow()
        .background {
            // 끌기 비율을 재려고 시트 높이를 읽는다.
            GeometryReader { proxy in
                Color.clear
                    .onAppear { height = proxy.size.height }
                    .onChange(of: proxy.size.height) { _, new in height = new }
            }
        }
        .offset(y: dragOffset)
        .gesture(drag)
        .sensoryFeedback(Haptic.selection.feedback, trigger: isPastThreshold)
        // 키보드 영역은 무시하지 않는다. 입력 칸이 있는 시트가 키보드 위로 올라온다.
        .ignoresSafeArea(.container, edges: .bottom)
        .accessibilityElement(children: .contain)
        .accessibilityAddTraits(.isModal)
        .accessibilityAction(.escape) { isPresented = false }
        .accessibilityIdentifier("AppSheet")
    }

    private var isPastThreshold: Bool {
        SheetDrag.shouldDismiss(translation: dragOffset, velocity: 0, height: height)
    }

    private var drag: some Gesture {
        DragGesture()
            .onChanged { value in
                dragOffset = max(value.translation.height, 0)
            }
            .onEnded { value in
                let velocity = value.velocity.height // pt/s (M5의 속도 700)
                if SheetDrag.shouldDismiss(translation: dragOffset, velocity: velocity, height: height) {
                    isPresented = false
                } else {
                    withAnimation(SheetDrag.returnAnimation(reduceMotion: reduceMotion)) { dragOffset = 0 }
                }
            }
    }
}

#Preview("화이트") {
    SheetPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    SheetPreview()
        .preferredColorScheme(.dark)
}

private struct SheetPreview: View {
    @State private var isPresented = true
    var body: some View {
        AppButton("시트 열기") { isPresented = true }
            .padding(Space.screen)
            .frame(maxHeight: .infinity)
            .appSheet(isPresented: $isPresented) {
                VStack(alignment: .leading, spacing: Space.s12) {
                    Text("이번 약을 건너뛸까요?")
                        .appFont(AppFont.sheetTitle)
                        .foregroundStyle(AppColor.text)
                    AppButton("건너뛰기", kind: .dark) { isPresented = false }
                }
            }
    }
}
