import SwiftUI
import YakDesign

/// 가족 탭 위의 초대 칸: 코드 카드, 만들기 전 카드, 가족장이 아닌 사람의 배너(FAM-9, FAM-12, 10-exceptions 2절).
struct InviteCard: View {
    let viewModel: FamilyViewModel

    var body: some View {
        switch viewModel.invite {
        case let .memberNote(text):
            InfoBanner(text, kind: .neutral, icon: .info)
                .accessibilityIdentifier("InviteMemberNote")
        case let .empty(expired):
            InviteEmptyCard(expired: expired, isCreating: viewModel.isCreatingInvite, onCreate: viewModel.createInvite)
        case let .code(_, remaining, urgent):
            InviteCodeCard(
                characters: viewModel.codeCharacters,
                accessibilityLabel: viewModel.codeAccessibilityLabel,
                remaining: remaining,
                urgent: urgent,
                onCopy: viewModel.copyCode,
                onShare: viewModel.shareCode,
                onNewCode: viewModel.requestNewCode
            )
        }
    }
}

/// `가족을 초대해요` (App-5-FamilyNew). 연 채 만료됐으면 만료 문구다(AC-4).
private struct InviteEmptyCard: View {
    let expired: Bool
    let isCreating: Bool
    let onCreate: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s6) {
            Text("family_tab_invite_empty_title")
                .appFont(AppFont.sectionTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
            Text(expired ? "family_tab_invite_expired_message" : "family_tab_invite_empty_message")
                .appFont(AppFont.sub14)
                .foregroundStyle(AppColor.sub)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.bottom, Space.s8)
            AppButton(String(localized: "family_tab_invite_create"), size: .small, action: onCreate)
                .disabled(isCreating)
                .accessibilityIdentifier("InviteCreate")
        }
        .padding(Space.s16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.card))
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("InviteEmptyCard")
    }
}

/// `초대 코드` 카드 (App-5-Family): 남은 시간, 6칸, 복사, 카카오톡으로 보내기, 새 코드 만들기.
private struct InviteCodeCard: View {
    let characters: [String]
    let accessibilityLabel: String
    let remaining: String
    let urgent: Bool
    let onCopy: () -> Void
    let onShare: () -> Void
    let onNewCode: () -> Void

    var body: some View {
        VStack(spacing: Space.s12) {
            ViewThatFits(in: .horizontal) {
                HStack {
                    title
                    Spacer(minLength: Space.s8)
                    remainingLabel
                }
                VStack(alignment: .leading, spacing: Space.s4) {
                    title
                    remainingLabel
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            HStack(spacing: Space.s8) {
                ForEach(characters.indices, id: \.self) { index in
                    Text(characters[index])
                        .appFont(AppFont.code)
                        .foregroundStyle(AppColor.text)
                        .padding(.vertical, Space.s10)
                        .frame(maxWidth: .infinity, minHeight: Size.touch)
                        .background(AppColor.surface, in: RoundedRectangle(cornerRadius: Radius.field))
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(accessibilityLabel))
            .accessibilityIdentifier("InviteCode")
            // 새 코드 만들기는 버튼 줄 바로 아래에 붙는다(App-5-Family).
            VStack(spacing: 0) {
                HStack(spacing: Space.s10) {
                    AppButton(
                        String(localized: "family_tab_invite_copy"),
                        kind: .outline,
                        size: .small,
                        icon: .copy,
                        action: onCopy
                    )
                    .accessibilityIdentifier("InviteCopy")
                    AppButton(
                        String(localized: "family_tab_invite_kakao"),
                        kind: .kakao,
                        size: .small,
                        icon: .kakao,
                        action: onShare
                    )
                    .accessibilityIdentifier("InviteShare")
                }
                AppButton(
                    String(localized: "family_tab_invite_new"),
                    kind: .ghost,
                    size: .small,
                    width: .hug,
                    icon: .refresh,
                    action: onNewCode
                )
                .accessibilityIdentifier("InviteNewCode")
            }
        }
        .padding(.horizontal, Space.s16)
        .padding(.top, Space.s16)
        .padding(.bottom, Space.s4)
        .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.card))
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("InviteCodeCard")
    }

    private var title: some View {
        Text("family_tab_invite_title")
            .appFont(AppFont.sectionTitle)
            .foregroundStyle(AppColor.text)
            .accessibilityAddTraits(.isHeader)
    }

    private var remainingLabel: some View {
        HStack(spacing: Space.s4) {
            AppIcon.clock.image(size: Size.iconButton)
                .accessibilityHidden(true)
            Text(remaining)
                .appFont(AppFont.timeHeader)
        }
        .foregroundStyle(urgent ? AppColor.warn : AppColor.sub)
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("InviteRemaining")
    }
}

#if DEBUG
    private struct InviteCardPreview: View {
        @State private var viewModel = FamilyViewModel.preview

        var body: some View {
            InviteCard(viewModel: viewModel)
                .padding(Space.s16)
                .task { await viewModel.load() }
        }
    }

    #Preview("화이트") {
        InviteCardPreview()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        InviteCardPreview()
            .preferredColorScheme(.dark)
    }
#endif
