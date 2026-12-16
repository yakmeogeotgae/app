import SwiftUI
import YakCore
import YakDesign

/// C2-NudgeSheet: 받는 사람, 보낼 말, `n명에게 보내기`(#29). 직접 쓰기는 2차다(D-163).
struct NudgeForm: View {
    let summary: String
    let nudge: NudgeViewModel
    let onSend: (_ flies: Bool) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("nudge_sheet_title")
                .appFont(AppFont.sheetTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
            Text(summary)
                .appFont(AppFont.sub14)
                .foregroundStyle(AppColor.sub)
                .padding(.bottom, Space.s10)
            // 큰 글자에서도 보내기 버튼이 남게, 제목과 버튼 사이만 스크롤한다(AC-15).
            FittingScroll {
                content
            }
            sendButton
        }
        .task { await nudge.load() }
        .task(id: nudge.waitVersion) { await nudge.countDown() }
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(nudge.recipients) { recipient in
                NudgeRecipientRow(recipient: recipient) { nudge.toggle(recipient.id) }
            }
            Text("nudge_sheet_message_label")
                .appFont(AppFont.label)
                .foregroundStyle(AppColor.sub)
                .padding(.top, Space.s12)
                .padding(.bottom, Space.s6)
                .accessibilityAddTraits(.isHeader)
            ChipFlow(spacing: Space.s8) {
                ForEach(nudge.messages.indices, id: \.self) { index in
                    ChoiceChip(nudge.messages[index], isSelected: nudge.selectedMessage == index) {
                        nudge.select(message: index)
                    }
                }
            }
            if let banner = nudge.banner {
                InfoBanner(banner, kind: .warn, icon: .hourglass)
                    .padding(.top, Space.s12)
                    .accessibilityIdentifier("NudgeBanner")
            }
        }
        .padding(.bottom, Space.s16)
    }

    private var isFlying: Bool {
        nudge.isSent && !reduceMotion
    }

    private var sendButton: some View {
        AppButton(String(localized: "nudge_sheet_send \(nudge.sendCount)"), icon: .send) {
            onSend(!reduceMotion)
        }
        .disabled(!nudge.canSend && !nudge.isSent)
        .allowsHitTesting(nudge.canSend)
        .opacity(isFlying ? 0 : 1)
        .overlay {
            // M6: 버튼 안 글자가 종이비행기로 바뀌어 오른쪽 위로 날아간다
            if !reduceMotion {
                AppIcon.send.image(size: Size.icon)
                    .foregroundStyle(AppColor.accent)
                    .offset(isFlying ? ComponentSize.planeFlight : .zero)
                    .opacity(isFlying ? 1 : 0)
                    .animation(Motion.enter(ComponentMotion.planeFlight), value: isFlying)
                    .accessibilityHidden(true)
            }
        }
        .accessibilityIdentifier("NudgeSend")
    }
}

/// 받는 사람 한 줄. 대기 중이면 흐리고 고를 수 없다(NOTI-16).
private struct NudgeRecipientRow: View {
    let recipient: NudgeViewModel.Recipient
    let action: () -> Void

    private var isWaiting: Bool {
        recipient.waitMinutes != nil
    }

    var body: some View {
        Button {
            // 누른 때만 울린다. 대기 시간이 선택을 풀 때는 울리지 않는다
            Haptic.selection.play()
            action()
        } label: {
            HStack(spacing: Space.s12) {
                MemberAvatar(icon: recipient.icon, size: ComponentSize.sheetActionBox)
                    .opacity(isWaiting ? ComponentSize.waitingOpacity : 1)
                VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                    Text(recipient.name)
                        .appFont(AppFont.rowTitle)
                        .foregroundStyle(isWaiting ? AppColor.sub : AppColor.text)
                    if let minutes = recipient.waitMinutes {
                        HStack(spacing: Space.s4) {
                            AppIcon.hourglass.image(size: Size.iconBadge)
                                .accessibilityHidden(true)
                            Text("nudge_wait \(minutes)")
                                .appFont(AppFont.sub13_5)
                        }
                        .foregroundStyle(AppColor.hint)
                    }
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
                mark
            }
            .padding(.vertical, Space.s8)
            .frame(minHeight: Size.touch)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .disabled(isWaiting)
        .accessibilityAddTraits(recipient.isSelected ? .isSelected : [])
        .accessibilityIdentifier("NudgeRecipient")
    }

    private var mark: some View {
        ZStack {
            if recipient.isSelected {
                Circle().fill(AppColor.accent)
                AppIcon.check.image(size: ComponentSize.fieldErrorIcon)
                    .foregroundStyle(AppColor.onAccent)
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
        NudgePreview()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        NudgePreview()
            .preferredColorScheme(.dark)
    }

    /// 시안(C2)의 심장약과, 6분이 남은 아빠
    private struct NudgePreview: View {
        @State private var viewModel: TodayViewModel = {
            let clock = FixedClock(MockData.designTime)
            let family = Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: [])
            let repository = TodayRepository(api: MockApiClient(clock: clock, scenario: .nudgeWaiting))
            return TodayViewModel(family: family, repository: repository, clock: clock)
        }()

        var body: some View {
            AppColor.page
                .ignoresSafeArea()
                .appSheet(isPresented: .constant(viewModel.sheet != nil), handleSpacing: Space.s12) {
                    if let content = viewModel.sheet {
                        DoseSheetView(content: content, viewModel: viewModel)
                    }
                }
                .task {
                    await viewModel.load()
                    viewModel.openNudge(MockData.ID.doseHeartPM)
                }
        }
    }
#endif
