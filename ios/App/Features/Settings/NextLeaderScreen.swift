import SwiftUI
import YakCore
import YakDesign

/// G5-NextLeader. 가족장이 탈퇴하기 전에 한 가족의 다음 가족장을 고른다(FAM-22).
struct NextLeaderScreen: View {
    @State private var viewModel: NextLeaderViewModel
    let onBack: () -> Void

    init(viewModel: NextLeaderViewModel, onBack: @escaping () -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: "", leading: .back, onLeading: onBack)
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    PageTitle(
                        String(localized: "next_leader_title"),
                        message: viewModel.message
                    )
                    .padding(.top, Space.s16)
                    LazyVStack(spacing: 0) {
                        ForEach(viewModel.candidates) { member in
                            LeaderRow(
                                member: member,
                                isSelected: viewModel.selectedId == member.id,
                                action: { viewModel.selectedId = member.id }
                            )
                        }
                    }
                    .padding(.top, Space.s12)
                    Text("next_leader_note")
                        .appFont(AppFont.sub13)
                        .foregroundStyle(AppColor.hint)
                        .padding(.top, Space.s12)
                }
                .padding(.horizontal, Space.screen)
                .padding(.bottom, Space.s24)
            }
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(viewModel.buttonTitle, action: viewModel.continueTapped)
                    .disabled(!viewModel.canContinue)
                    .accessibilityIdentifier("NextLeaderContinue")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("NextLeaderScreen")
    }
}

/// 회원 아이콘, 닉네임, 오른쪽 라디오. 아래 line (G5).
private struct LeaderRow: View {
    let member: Member
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Space.s12) {
                MemberAvatar(icon: member.icon.flatMap(MemberIcon.init(rawValue:)), size: SettingsLayout.leaderAvatar)
                    .accessibilityHidden(true)
                Text(member.nickname ?? "")
                    .appFont(AppFont.rowTitle)
                    .foregroundStyle(AppColor.text)
                    .frame(maxWidth: .infinity, alignment: .leading)
                RadioMark(isSelected: isSelected)
            }
            .padding(.vertical, SettingsLayout.leaderRowVertical)
            .frame(minHeight: Size.touch)
            .overlay(alignment: .bottom) {
                Rectangle().fill(AppColor.line).frame(height: Stroke.card)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .sensoryFeedback(Haptic.selection.feedback, trigger: isSelected)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .accessibilityIdentifier("NextLeaderRow-\(member.id)")
    }
}

/// G5의 라디오. 켜짐 accent로 채운 원과 page 색 점(화이트 흰색, 다크 어두운 색), 꺼짐 line 테두리.
private struct RadioMark: View {
    let isSelected: Bool

    var body: some View {
        ZStack {
            if isSelected {
                Circle().fill(AppColor.accent)
                Circle().fill(AppColor.page).padding(Size.check / 3)
            } else {
                Circle().strokeBorder(AppColor.line, lineWidth: Stroke.checkOff)
            }
        }
        .frame(width: Size.check, height: Size.check)
        .accessibilityHidden(true)
    }
}

#if DEBUG
    #Preview("화이트") {
        NextLeaderScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        NextLeaderScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.dark)
    }

    extension NextLeaderViewModel {
        static var preview: NextLeaderViewModel {
            let me = Member(id: MockData.ID.taepung, nickname: "태풍", icon: "cloud")
            let family = Family(id: MockData.ID.family, name: "콩이네", leaderId: me.id, members: [
                me,
                Member(id: MockData.ID.sister, nickname: "누나", icon: "sun"),
                Member(id: MockData.ID.mom, nickname: "엄마", icon: "flower"),
                Member(id: MockData.ID.dad, nickname: "아빠", icon: "leaf"),
            ])
            return NextLeaderViewModel(
                draft: WithdrawDraft(plan: WithdrawalPlan(me: me, families: [family])),
                onContinue: { _ in }
            )
        }
    }
#endif
