import SwiftUI

/// 오늘 머리 영역 (14-components.md 3절, App-2-Home).
/// 화이트: 위쪽 accent 면 + 그 아래 page 면이 모서리 26으로 겹쳐 올라온다.
/// 다크: page 배경 + 좌우 16 여백의 accent 카드(모서리 26, 높이 154).
/// 머리글은 두 줄(`오늘 3/6` / `챙겼어요`)이고, 문장과 진행률은 화면의 뷰모델이 정한다.
/// 숫자와 진행바는 0.5초에 바뀌고(M1 ④), 문장과 마스코트는 0.4초 크로스페이드로 바뀐다(M7).
public struct TodayHeader: View {
    private let familyName: String
    private let dateText: String
    private let countText: String
    private let statusText: String
    private let progress: Double
    private let mood: MascotMood
    private let familyHint: String?
    private let onFamilyTap: () -> Void
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init(
        familyName: String,
        dateText: String,
        countText: String,
        statusText: String,
        progress: Double,
        mood: MascotMood,
        familyHint: String? = nil,
        onFamilyTap: @escaping () -> Void
    ) {
        self.familyName = familyName
        self.dateText = dateText
        self.countText = countText
        self.statusText = statusText
        self.progress = min(max(progress, 0), 1)
        self.mood = mood
        self.familyHint = familyHint
        self.onFamilyTap = onFamilyTap
    }

    public var body: some View {
        if colorScheme == .dark {
            darkBody
        } else {
            lightBody
        }
    }

    private var lightBody: some View {
        VStack(alignment: .leading, spacing: Space.s12) {
            familyButton(color: AppColor.onAccent)
            summary(headlineStyle: AppFont.todayHeadline)
        }
        .padding(.horizontal, Space.screen)
        .padding(.bottom, Space.s24 + Radius.todayCard)
        .background(AppColor.accent.ignoresSafeArea(edges: .top))
        .overlay(alignment: .bottom) {
            UnevenRoundedRectangle(
                topLeadingRadius: Radius.todayCard,
                topTrailingRadius: Radius.todayCard,
                style: .continuous
            )
            .fill(AppColor.page)
            .frame(height: Radius.todayCard)
            .accessibilityHidden(true)
        }
    }

    private var darkBody: some View {
        VStack(alignment: .leading, spacing: Space.s12) {
            familyButton(color: AppColor.text)
                .padding(.horizontal, Space.screen)
            summary(headlineStyle: AppFont.todayHeadlineCard)
                .padding(.horizontal, Space.screen)
                .frame(maxWidth: .infinity, minHeight: ComponentSize.todayCard)
                .background(AppColor.accent, in: RoundedRectangle(cornerRadius: Radius.todayCard, style: .continuous))
                .padding(.horizontal, Space.s16)
        }
        .padding(.bottom, Space.s28)
        .background(AppColor.page)
    }

    private func familyButton(color: Color) -> some View {
        Button(action: onFamilyTap) {
            HStack(spacing: Space.s6) {
                Text(familyName)
                    .appFont(AppFont.sheetTitle)
                AppIcon.chevD.image(size: Size.iconButton)
                    .accessibilityHidden(true)
            }
            .foregroundStyle(color)
            .frame(minHeight: Size.touch)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityHint(familyHint.map { Text($0) } ?? Text(""))
        .accessibilityIdentifier("TodayFamilyName")
    }

    private func summary(headlineStyle: AppTextStyle) -> some View {
        HStack(alignment: .center, spacing: Space.s28) {
            VStack(alignment: .leading, spacing: Space.s4) {
                Text(dateText)
                    .appFont(AppFont.timeHeader)
                VStack(alignment: .leading, spacing: 0) {
                    Text(countText)
                        .contentTransition(MotionRule.moves(reduceMotion: reduceMotion) ? .numericText() : .opacity)
                        .animation(
                            Motion.resolve(Motion.enter(Motion.progress), reduceMotion: reduceMotion),
                            value: countText
                        )
                    ZStack(alignment: .leading) {
                        Text(statusText)
                            .id(statusText)
                            .transition(.opacity)
                    }
                    .animation(Motion.resolve(crossfade, reduceMotion: reduceMotion), value: statusText)
                }
                .appFont(headlineStyle)
                .fixedSize(horizontal: false, vertical: true)
                ProgressTrack(progress: progress)
                    .padding(.top, Space.s16)
            }
            .foregroundStyle(AppColor.onAccent)
            .accessibilityElement(children: .combine)
            ZStack {
                Mascot(mood, size: Size.mascotHeader, sticker: true)
                    .id(mood)
                    .transition(.opacity)
            }
            .animation(Motion.resolve(crossfade, reduceMotion: reduceMotion), value: mood)
            .accessibilityHidden(true)
        }
    }

    /// M7 다 챙김의 크로스페이드
    private var crossfade: Animation {
        .easeInOut(duration: ComponentMotion.allDoneFade)
    }
}

/// 진행바. 높이 8, 흰색 30% 바탕.
private struct ProgressTrack: View {
    let progress: Double
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Capsule()
            .fill(AppColor.onAccent.opacity(ComponentSize.progressTrackOpacity))
            .frame(height: Size.progressBar)
            .overlay(alignment: .leading) {
                GeometryReader { proxy in
                    Capsule()
                        .fill(AppColor.onAccent)
                        .frame(width: proxy.size.width * progress)
                }
            }
            .animation(Motion.resolve(Motion.enter(Motion.progress), reduceMotion: reduceMotion), value: progress)
            .accessibilityHidden(true)
    }
}

#Preview("화이트") {
    TodayHeaderPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    TodayHeaderPreview()
        .preferredColorScheme(.dark)
}

private struct TodayHeaderPreview: View {
    var body: some View {
        VStack(spacing: 0) {
            TodayHeader(
                familyName: "콩이네",
                dateText: "12월 4일 금요일",
                countText: "오늘 3/6",
                statusText: "챙겼어요",
                progress: 0.5,
                mood: .happy
            ) {}
            Spacer()
        }
        .background(AppColor.page)
    }
}
