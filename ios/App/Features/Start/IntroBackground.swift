import SwiftUI
import YakDesign

/// 소개 화면(H1-Splash, App-1-Login)의 주색 단색 배경과 아래쪽 옅은 언덕(DESIGN.md 규칙 1).
struct IntroBackground: View {
    /// 언덕 꼭대기가 화면 아래에서 떨어진 거리
    let hillHeight: CGFloat

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            ZStack {
                AppColor.accent
                Circle()
                    .fill(AppColor.onAccent.opacity(StartLayout.hillOpacity))
                    .frame(width: StartLayout.hillRadius * 2, height: StartLayout.hillRadius * 2)
                    .position(x: size.width / 2, y: size.height - hillHeight + StartLayout.hillRadius)
            }
        }
        .ignoresSafeArea()
        .accessibilityHidden(true)
    }
}

#Preview("화이트") {
    IntroBackground(hillHeight: StartLayout.loginHillHeight)
        .preferredColorScheme(.light)
}

#Preview("다크") {
    IntroBackground(hillHeight: StartLayout.loginHillHeight)
        .preferredColorScheme(.dark)
}
