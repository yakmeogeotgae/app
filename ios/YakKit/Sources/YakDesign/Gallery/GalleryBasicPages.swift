#if DEBUG
    import SwiftUI

    struct GalleryButtonsPage: View {
        var body: some View {
            GalleryScaffold(title: "버튼", background: AppColor.page) {
                GalleryCaption(text: "large · fill")
                ForEach(ButtonKind.allCases, id: \.self) { kind in
                    AppButton(Self.title(kind), kind: kind, icon: Self.icon(kind)) {}
                }
                GalleryCaption(text: "small · hug · icon · disabled")
                HStack(spacing: Space.s10) {
                    AppButton("다시 시도", kind: .secondary, size: .small, width: .hug, icon: .refresh) {}
                    AppButton("약 등록하기", kind: .tint, size: .small, width: .hug) {}
                    AppButton("꺼짐", size: .small, width: .hug) {}
                        .disabled(true)
                }
                HStack(spacing: Space.s10) {
                    AppButton("그만두기", kind: .secondary, size: .small) {}
                    AppButton("기록 취소", kind: .dark, size: .small) {}
                }
                AppButton("동의하고 계속하기") {}
                    .disabled(true)
            }
        }

        private static func title(_ kind: ButtonKind) -> String {
            switch kind {
            case .primary: "먹였어요"
            case .secondary: "그만두기"
            case .tint: "약 등록하기"
            case .dark: "건너뛰기"
            case .danger: "처방 끝내기"
            case .dangerSolid: "내보내기"
            case .outline: "다른 코드 입력하기"
            case .ghost: "나중에 할게요"
            case .kakao: "카카오로 시작하기"
            case .apple: "Apple로 시작하기"
            }
        }

        private static func icon(_ kind: ButtonKind) -> AppIcon? {
            switch kind {
            case .kakao: .kakao
            case .apple: .apple
            default: nil
            }
        }
    }

    struct GalleryStatusPage: View {
        @State private var chip = 1
        @State private var segment = 0

        var body: some View {
            GalleryScaffold(title: "상태", background: AppColor.page) {
                GalleryCaption(text: "StatusBadge")
                HStack(spacing: Space.s6) {
                    StatusBadge("먹임", kind: .done, icon: .check)
                    StatusBadge("놓침", kind: .miss)
                    StatusBadge("건너뜀", kind: .skip, icon: .skip)
                    StatusBadge("탈퇴", kind: .neutral)
                }
                HStack(spacing: Space.s6) {
                    StatusBadge("가족장", kind: .accent, icon: .crown)
                    StatusBadge("안내", kind: .info, icon: .info)
                    StatusBadge("12분 남았어요", kind: .warn, icon: .hourglass)
                }
                GalleryCaption(text: "InfoBanner")
                InfoBanner("시각과 반복을 바꾸면 내일부터 적용돼요.", kind: .info, icon: .info)
                InfoBanner(
                    "고른 사람이 모두 10분 안에 이미 잔소리를 받았어요. 아빠는 6분 뒤, 누나는 4분 뒤에 보낼 수 있어요.",
                    kind: .warn,
                    icon: .hourglass
                )
                InfoBanner("오후 7:00 약 1개를 놓쳤어요. 먹였다면 밤 12시 전까지 기록해 주세요.", kind: .miss, icon: .warn)
                InfoBanner("콩이는 오늘 심장약을 이미 먹였어요.", kind: .accent, icon: .pill, actionTitle: "보기") {}
                InfoBanner("기록이 있어서 처방을 삭제할 수는 없어요", kind: .neutral, icon: .lock)
                GalleryCaption(text: "ChoiceChip")
                HStack(spacing: Space.s8) {
                    ForEach(Array(["지금 (오후 8:10)", "예정 시각 (오후 7:00)"].enumerated()), id: \.offset) { index, title in
                        ChoiceChip(title, isSelected: chip == index) { chip = index }
                            .accessibilityIdentifier("GalleryChip\(index)")
                    }
                }
                GalleryCaption(text: "Segmented")
                Segmented(
                    items: [
                        SegmentedItem(id: 0, title: "매일"),
                        SegmentedItem(id: 1, title: "요일마다"),
                        SegmentedItem(id: 2, title: "며칠마다"),
                    ],
                    selection: $segment
                )
            }
        }
    }

    #Preview("화이트") {
        GalleryButtonsPage()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        GalleryStatusPage()
            .preferredColorScheme(.dark)
    }
#endif
