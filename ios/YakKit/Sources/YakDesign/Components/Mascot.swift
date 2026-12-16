import SwiftUI

/// 마스코트(14-components.md 9절). 코랄 면 위에서는 sticker: true (흰 테두리). 장식 그림이다.
/// shadow는 바닥 그림자다. 흔들리거나 떠 있는 마스코트는 끈다.
public struct Mascot: View {
    public let mood: MascotMood
    public var size: CGFloat
    public var sticker: Bool
    public var shadow: Bool
    public init(_ mood: MascotMood, size: CGFloat = Size.mascotEmpty, sticker: Bool = false, shadow: Bool = true) {
        self.mood = mood
        self.size = size
        self.sticker = sticker
        self.shadow = shadow
    }

    public var body: some View {
        Image("mascot_\(mood.rawValue)\(sticker ? "_sticker" : "")")
            .resizable()
            .scaledToFit()
            .frame(width: size, height: size)
            .background {
                if shadow {
                    Ellipse()
                        .fill(ComponentMascot.shadow)
                        .frame(
                            width: size * ComponentMascot.shadowWidth,
                            height: size * ComponentMascot.shadowHeight
                        )
                        .offset(y: size * ComponentMascot.shadowOffset)
                }
            }
            .accessibilityHidden(true)
    }
}

private struct MascotPreview: View {
    var body: some View {
        VStack(spacing: Space.s12) {
            ForEach(MascotMood.allCases, id: \.self) { mood in
                Mascot(mood)
            }
            Mascot(.happy, size: Size.mascotError, sticker: true)
                .background(AppColor.accent)
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}

#Preview("화이트") {
    MascotPreview()
}

#Preview("다크") {
    MascotPreview()
        .preferredColorScheme(.dark)
}
