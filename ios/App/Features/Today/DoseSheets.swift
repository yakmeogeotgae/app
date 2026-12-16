import SwiftUI
import YakCore
import YakDesign

/// 오늘 화면의 시트 셋: 복용 시트(R0), 건너뛰기 시트(R2), 기록 시트(#22). `MainView`의 `appSheet` 안에 그린다.
struct DoseSheetView: View {
    let content: DoseSheetContent
    let viewModel: TodayViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            switch content.body {
            case let .actions(actions):
                DoseSheetHeader(content: content)
                DoseActionRows(
                    actions: actions,
                    onGive: viewModel.giveFromSheet,
                    onSkip: viewModel.openSkip,
                    // 잔소리 시트(C2)는 #29다.
                    onNudge: viewModel.closeSheet
                )
            case let .skip(summary):
                SkipForm(summary: summary, viewModel: viewModel)
            case let .record(record):
                DoseSheetHeader(content: content, badge: record.isSkip)
                DoseRecordSection(record: record, onCancel: viewModel.requestCancel)
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("DoseSheet")
    }
}

/// 아바타, `{약} {양}`, `{반려동물} · {예정 시각}`. 기록 시트는 상태 배지를 붙인다.
private struct DoseSheetHeader: View {
    let content: DoseSheetContent
    var badge: Bool?

    var body: some View {
        HStack(spacing: Space.s14) {
            PetAvatar(icon: content.petIcon, size: FamilyLayout.menuAvatar)
            VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                Text(content.title)
                    .appFont(AppFont.sheetTitle)
                    .foregroundStyle(AppColor.text)
                    .accessibilityAddTraits(.isHeader)
                Text(content.subtitle)
                    .appFont(content.isMissed ? AppFont.timeHeader : AppFont.sub14)
                    .foregroundStyle(content.isMissed ? AppColor.miss : AppColor.sub)
            }
            Spacer(minLength: 0)
            if let isSkip = badge {
                StatusBadge(
                    String(localized: isSkip ? "record_sheet_badge_skip" : "record_sheet_badge_done"),
                    kind: isSkip ? .skip : .done,
                    icon: isSkip ? .skip : .check
                )
            }
        }
        .padding(.bottom, Space.s10)
    }
}

/// R0의 행: 먹였어요, 건너뛰기, 잔소리하기
private struct DoseActionRows: View {
    let actions: DoseSheetContent.Actions
    let onGive: () -> Void
    let onSkip: () -> Void
    let onNudge: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            switch actions.give {
            case .available:
                row(
                    String(localized: "dose_sheet_give"), String(localized: "dose_sheet_give_note"),
                    icon: .check, color: AppColor.accent, titleColor: AppColor.accent, action: onGive
                )
                .accessibilityIdentifier("DoseSheetGive")
            case let .from(text):
                Text(text)
                    .appFont(AppFont.waitNote)
                    .foregroundStyle(AppColor.hint)
                    .padding(.vertical, Space.rowVertical)
            case .none:
                EmptyView()
            }
            if actions.canSkip {
                row(
                    String(localized: "dose_sheet_skip"), String(localized: "dose_sheet_skip_note"),
                    icon: .skip, action: onSkip
                )
                .accessibilityIdentifier("DoseSheetSkip")
            }
            if actions.canNudge {
                row(
                    String(localized: "dose_sheet_nudge"), String(localized: "dose_sheet_nudge_note"),
                    icon: .bell, action: onNudge
                )
                .accessibilityIdentifier("DoseSheetNudge")
            }
        }
    }

    private func row(
        _ title: String,
        _ note: String,
        icon: AppIcon,
        color: Color = AppColor.text,
        titleColor: Color = AppColor.text,
        action: @escaping () -> Void
    ) -> some View {
        ListRow(
            title: title,
            titleColor: titleColor,
            subtitle: note,
            showsChevron: false,
            action: action,
            leading: {
                RowIcon(icon: icon, color: color)
                    .frame(width: Size.touch, height: Size.touch)
                    .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
            }
        )
    }
}

/// R2: 빠른 사유 칩, 사유 입력(0/200), 그만두기와 건너뛰기
private struct SkipForm: View {
    let summary: String
    @Bindable var viewModel: TodayViewModel

    private var reasons: [String] {
        ["skip_reason_rest", "skip_reason_vomit", "skip_reason_out"].map {
            String(localized: String.LocalizationValue($0))
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("skip_sheet_title")
                .appFont(AppFont.sheetTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
                .padding(.bottom, Space.s12)
            VStack(alignment: .leading, spacing: 0) {
                Text(summary)
                Text("skip_sheet_note")
            }
            .appFont(AppFont.sub14)
            .foregroundStyle(AppColor.sub)
            .padding(.bottom, Space.s14)
            ChipFlow(spacing: Space.s8) {
                ForEach(reasons, id: \.self) { reason in
                    ChoiceChip(reason, isSelected: viewModel.skipReason == reason) {
                        viewModel.skipReason = reason
                    }
                }
            }
            .padding(.bottom, Space.s12)
            AppTextField(
                label: String(localized: "skip_reason_label"),
                text: $viewModel.skipReason,
                limit: TodayViewModel.skipReasonLimit,
                isMultiline: true
            )
            .padding(.bottom, Space.s12)
            HStack(spacing: Space.s10) {
                AppButton(String(localized: "common_cancel"), kind: .secondary) { viewModel.closeSheet() }
                    .accessibilityIdentifier("SkipCancel")
                AppButton(String(localized: "skip_sheet_confirm"), kind: .dark) { viewModel.confirmSkip() }
                    .disabled(!viewModel.canConfirmSkip)
                    .accessibilityIdentifier("SkipConfirm")
            }
        }
    }
}

/// 기록한 사람과 시각, 건너뛴 사유, 내 기록이면 `기록 취소하기`
private struct DoseRecordSection: View {
    let record: DoseSheetContent.Record
    let onCancel: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s14) {
            VStack(alignment: .leading, spacing: Space.s6) {
                HStack(spacing: Space.s8) {
                    MemberAvatar(icon: record.recorderIcon, size: ComponentSize.memberInline)
                    Text("\(record.recorderName) · \(record.timeText)")
                        .appFont(AppFont.rowTitle)
                        .foregroundStyle(AppColor.text)
                }
                if let reason = record.reason {
                    Text(reason)
                        .appFont(AppFont.sub14)
                        .foregroundStyle(AppColor.sub)
                }
            }
            .padding(.vertical, Space.s8)
            .accessibilityElement(children: .combine)
            if record.canCancel {
                AppButton(String(localized: "record_sheet_cancel"), kind: .danger, action: onCancel)
                    .accessibilityIdentifier("RecordSheetCancel")
            } else if let note = record.othersNote {
                Text(note)
                    .appFont(AppFont.sub14)
                    .foregroundStyle(AppColor.sub)
                    .accessibilityIdentifier("RecordSheetOthers")
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// 칩을 왼쪽부터 채우고 넘치면 다음 줄로 내린다(R2). 줄 사이는 칩의 누를 곳(44)이 만드는 여백이다.
private struct ChipFlow: Layout {
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache _: inout ()) -> CGSize {
        let frames = frames(width: proposal.width ?? .infinity, subviews: subviews)
        return CGSize(
            width: proposal.width ?? frames.map(\.maxX).max() ?? 0,
            height: frames.map(\.maxY).max() ?? 0
        )
    }

    func placeSubviews(in bounds: CGRect, proposal _: ProposedViewSize, subviews: Subviews, cache _: inout ()) {
        for (subview, frame) in zip(subviews, frames(width: bounds.width, subviews: subviews)) {
            subview.place(
                at: CGPoint(x: bounds.minX + frame.minX, y: bounds.minY + frame.minY),
                proposal: ProposedViewSize(frame.size)
            )
        }
    }

    private func frames(width: CGFloat, subviews: Subviews) -> [CGRect] {
        var origin = CGPoint.zero
        var lineHeight: CGFloat = 0
        return subviews.map { subview in
            let size = subview.sizeThatFits(ProposedViewSize(width: width, height: nil))
            if origin.x > 0, origin.x + size.width > width {
                origin = CGPoint(x: 0, y: origin.y + lineHeight)
                lineHeight = 0
            }
            let frame = CGRect(origin: origin, size: size)
            origin.x += size.width + spacing
            lineHeight = max(lineHeight, size.height)
            return frame
        }
    }
}

@MainActor
extension TodayDialog {
    /// 화면에 띄울 다이얼로그 값. 버튼은 뷰모델의 행동을 부른다.
    func content(viewModel: TodayViewModel) -> AppDialogContent {
        let close = AppDialogButton(String(localized: "common_ok"), kind: .primary) { viewModel.closeDialog() }
        switch self {
        case let .cancel(doseId, title, message, confirm):
            return AppDialogContent(
                title: title,
                message: message,
                actions: .pair(
                    cancel: AppDialogButton(String(localized: "common_cancel"), kind: .secondary) {
                        viewModel.closeDialog()
                    },
                    confirm: AppDialogButton(confirm, kind: .dark) { viewModel.confirmCancel(doseId) }
                )
            )
        case let .alreadyRecorded(icon, title, message):
            return AppDialogContent(
                icon: icon.map(AppDialogIcon.member),
                title: title,
                message: message,
                actions: .single(close),
                shakes: true
            )
        case .timePassed:
            return AppDialogContent(
                icon: .symbol(.clock),
                title: String(localized: "dose_time_passed_title"),
                message: String(localized: "dose_time_passed_message"),
                actions: .single(close)
            )
        case .stale:
            return AppDialogContent(
                title: String(localized: "dose_stale_title"),
                message: String(localized: "dose_stale_message"),
                actions: .single(close)
            )
        }
    }
}
