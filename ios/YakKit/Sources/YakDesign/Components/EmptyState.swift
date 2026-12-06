import SwiftUI

/// 빈 상태 (14-components.md 9절, 10-exceptions-and-copy.md 8절).
/// 마스코트 64 + 제목 16/800 + 설명 13 sub + tint 작은 버튼(선택).
public struct EmptyState: View {
    private let mood: MascotMood
    private let title: String
    private let message: String?
    private let actionTitle: String?
    private let action: (() -> Void)?

    public init(
        mood: MascotMood = .happy,
        title: String,
        message: String? = nil,
        actionTitle: String? = nil,
        action: (() -> Void)? = nil
    ) {
        self.mood = mood
        self.title = title
        self.message = message
        self.actionTitle = actionTitle
        self.action = action
    }

    public var body: some View {
        VStack(spacing: Space.s4) {
            Mascot(mood, size: Size.mascotEmpty)
                .padding(.bottom, Space.s8)
            Text(title)
                .appFont(AppFont.emptyTitle)
                .foregroundStyle(AppColor.text)
            if let message {
                Text(message)
                    .appFont(AppFont.sub13)
                    .foregroundStyle(AppColor.sub)
            }
            if let actionTitle, let action {
                AppButton(actionTitle, kind: .tint, size: .small, width: .hug, action: action)
                    .padding(.top, Space.s10)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
    }
}

/// 전체 화면 오류 (14-components.md 9절, 10-exceptions-and-copy.md 7절, Z6b).
/// 마스코트 sad 110 + 제목 22/800 + 설명 + 다시 시도.
public struct FullScreenError: View {
    private let title: String
    private let message: String
    private let retryTitle: String
    private let onRetry: () -> Void

    public init(title: String, message: String, retryTitle: String, onRetry: @escaping () -> Void) {
        self.title = title
        self.message = message
        self.retryTitle = retryTitle
        self.onRetry = onRetry
    }

    public var body: some View {
        VStack(spacing: Space.s8) {
            Mascot(.sad, size: Size.mascotError)
                .padding(.bottom, Space.s8)
            Text(title)
                .appFont(AppFont.errorTitle)
                .foregroundStyle(AppColor.text)
            Text(message)
                .appFont(AppFont.body)
                .foregroundStyle(AppColor.sub)
            AppButton(retryTitle, kind: .secondary, size: .small, width: .hug, icon: .refresh, action: onRetry)
                .padding(.top, Space.s20)
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, Space.screen)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(AppColor.page)
    }
}

#Preview("화이트") {
    EmptyStatePreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    EmptyStatePreview()
        .preferredColorScheme(.dark)
}

private struct EmptyStatePreview: View {
    var body: some View {
        VStack {
            EmptyState(
                title: "오늘은 먹일 약이 없어요",
                message: "약을 등록하고 반려동물에게 걸면 여기에 보여요",
                actionTitle: "약 등록하기"
            ) {}
            FullScreenError(
                title: "잠시 문제가 생겼어요",
                message: "오늘 약을 불러오지 못했어요.\n잠시 뒤에 다시 시도해 주세요.",
                retryTitle: "다시 시도"
            ) {}
        }
        .background(AppColor.page)
    }
}
