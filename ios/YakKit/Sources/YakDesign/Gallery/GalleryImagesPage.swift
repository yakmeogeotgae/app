#if DEBUG
    import SwiftUI

    /// 아바타, 마스코트, 빈 상태(Z7), 전체 화면 오류(Z6b), 발도장
    struct GalleryImagesPage: View {
        @State private var pawCount = 0

        var body: some View {
            GalleryScaffold(title: "그림") {
                GalleryCaption(text: "PetAvatar")
                HStack(spacing: Space.s6) {
                    ForEach(PetIcon.allCases, id: \.self) { icon in
                        PetAvatar(icon: icon, size: Size.icon + Space.s12, selected: icon == .cat1)
                    }
                }
                GalleryCaption(text: "MemberAvatar")
                HStack(spacing: Space.s6) {
                    ForEach(MemberIcon.allCases, id: \.self) { icon in
                        MemberAvatar(icon: icon, size: Size.icon + Space.s12)
                    }
                    MemberAvatar(icon: nil, size: Size.icon + Space.s12)
                }
                GalleryCaption(text: "Mascot")
                HStack(spacing: Space.s6) {
                    ForEach(MascotMood.allCases, id: \.self) { mood in
                        Mascot(mood, size: Size.mascotEmpty)
                    }
                }
                GalleryCaption(text: "PawBurst")
                AppButton("먹였어요", size: .small, width: .hug) { pawCount += 1 }
                    .overlay { PawBurst(trigger: pawCount) }
                    .frame(maxWidth: .infinity)

                GalleryCaption(text: "EmptyState")
                AppCard {
                    EmptyState(
                        title: "오늘은 먹일 약이 없어요",
                        message: "약을 등록하고 반려동물에게 걸면 여기에 보여요",
                        actionTitle: "약 등록하기"
                    ) {}
                        .padding(.vertical, Space.s20)
                }
                AppCard {
                    EmptyState(
                        title: "가족을 초대해 보세요",
                        message: "함께 챙기면 놓치는 약이 줄어요",
                        actionTitle: "초대 코드 만들기"
                    ) {}
                        .padding(.vertical, Space.s20)
                }
                AppCard {
                    EmptyState(mood: .sleep, title: "이날은 기록이 없어요", message: "먹일 약이 없던 날이에요")
                        .padding(.vertical, Space.s20)
                }
                AppCard {
                    EmptyState(mood: .sleep, title: "별이 된 아이가 없어요")
                        .padding(.vertical, Space.s20)
                }

                GalleryCaption(text: "FullScreenError")
                FullScreenError(
                    title: "잠시 문제가 생겼어요",
                    message: "오늘 약을 불러오지 못했어요.\n잠시 뒤에 다시 시도해 주세요.",
                    retryTitle: "다시 시도"
                ) {}
                    .padding(.vertical, Space.s28)
                    .clipShape(RoundedRectangle(cornerRadius: Radius.card, style: .continuous))
            }
        }
    }

    #Preview("화이트") {
        GalleryImagesPage()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        GalleryImagesPage()
            .preferredColorScheme(.dark)
    }
#endif
