import SwiftUI
import YakDesign

/// A1, G6의 둥근 체크. 켜짐 accent 원 + 흰 체크, 꺼짐 line 2 테두리.
struct RoundCheck: View {
    let isOn: Bool
    let size: CGFloat

    var body: some View {
        ZStack {
            if isOn {
                Circle().fill(AppColor.accent)
                AppIcon.check.image(size: size * StartLayout.checkMarkRatio)
                    .foregroundStyle(AppColor.onAccent)
            } else {
                Circle().strokeBorder(AppColor.line, lineWidth: Stroke.checkOff)
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

#Preview("화이트") {
    HStack { RoundCheck(isOn: true, size: Size.check); RoundCheck(isOn: false, size: Size.check) }
        .preferredColorScheme(.light)
}

#Preview("다크") {
    HStack { RoundCheck(isOn: true, size: Size.check); RoundCheck(isOn: false, size: Size.check) }
        .background(AppColor.page)
        .preferredColorScheme(.dark)
}
