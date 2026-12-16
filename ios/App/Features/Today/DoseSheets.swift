import SwiftUI
import YakCore
import YakDesign

/// 오늘 화면의 시트 넷: 복용 시트(R0), 건너뛰기 시트(R2), 기록 시트(#22), 잔소리 시트(C2, #29). `MainView`의 `appSheet` 안에 그린다.
struct DoseSheetView: View {
    let content: DoseSheetContent
    let viewModel: TodayViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            switch content.body {
            case let .actions(actions):
                DoseSheetHeader(content: content)
                FittingScroll {
                    DoseActionRows(
                        actions: actions,
                        onGive: viewModel.giveFromSheet,
                        onSkip: viewModel.openSkip,
                        onNudge: viewModel.openNudgeFromSheet
                    )
                }
            case let .skip(summary):
                SkipForm(summary: summary, viewModel: viewModel)
            case let .nudge(summary):
                if let nudge = viewModel.nudge {
                    NudgeForm(summary: summary, nudge: nudge, onSend: viewModel.confirmNudge)
                        .id(ObjectIdentifier(nudge))
                }
            case let .record(record):
                DoseSheetHeader(content: content, badge: record.isSkip, avatarSize: FamilyLayout.menuAvatar)
                FittingScroll {
                    DoseRecordSection(record: record, onCancel: viewModel.requestCancel)
                }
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
    /// 복용 시트는 44(R0), 기록 시트는 48(R3)
    var avatarSize = Size.petAvatarRow

    var body: some View {
        HStack(spacing: Space.s14) {
            PetAvatar(icon: content.petIcon, size: avatarSize)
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
                    .frame(width: ComponentSize.sheetActionBox, height: ComponentSize.sheetActionBox)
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

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("skip_sheet_title")
                .appFont(AppFont.sheetTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
                .padding(.bottom, Space.s12)
            // 큰 글자와 키보드에서도 버튼이 남게, 제목과 버튼 사이만 스크롤한다(AC-25).
            FittingScroll {
                form
            }
            buttonLayout {
                AppButton(String(localized: "common_cancel"), kind: .secondary) { viewModel.closeSheet() }
                    .accessibilityIdentifier("SkipCancel")
                AppButton(String(localized: "skip_sheet_confirm"), kind: .dark) { viewModel.confirmSkip() }
                    .disabled(!viewModel.canConfirmSkip)
                    .accessibilityIdentifier("SkipConfirm")
            }
        }
    }

    /// 손쉬운 사용 크기에서는 버튼 글자가 낱말 가운데에서 끊기지 않게 위아래로 놓는다.
    private var buttonLayout: AnyLayout {
        dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(spacing: Space.s10))
            : AnyLayout(HStackLayout(spacing: Space.s10))
    }

    private var form: some View {
        VStack(alignment: .leading, spacing: 0) {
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
        }
    }
}

/// 내용의 높이만큼 차지하고, 자리가 모자라면 스크롤한다.
struct FittingScroll<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        IdealHeightLimit {
            ScrollView {
                content.frame(maxWidth: .infinity, alignment: .leading)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
        }
    }
}

/// 제안받은 높이와 내용의 높이 중 작은 쪽. 첫 배치에 높이가 정해져 시트가 뜨는 동안 행이 움직이지 않는다.
private struct IdealHeightLimit: Layout {
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache _: inout ()) -> CGSize {
        guard let subview = subviews.first else { return .zero }
        let ideal = subview.sizeThatFits(ProposedViewSize(width: proposal.width, height: nil))
        return CGSize(width: ideal.width, height: min(ideal.height, proposal.height ?? ideal.height))
    }

    func placeSubviews(in bounds: CGRect, proposal _: ProposedViewSize, subviews: Subviews, cache _: inout ()) {
        subviews.first?.place(at: bounds.origin, proposal: ProposedViewSize(bounds.size))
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
                    Text(record.recorderLine)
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
struct ChipFlow: Layout {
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

/// 오늘 화면의 뷰모델에서 `MainView`가 띄울 시트와 다이얼로그를 고른다. 가족을 바꾸면 새 뷰모델이라 둘 다 없다(AC-23).
@MainActor
enum TodayModals {
    static func showsSheet(_ viewModel: TodayViewModel?) -> Bool {
        viewModel?.sheet != nil
    }

    static func dialog(of viewModel: TodayViewModel?) -> AppDialogContent? {
        guard let viewModel else { return nil }
        return viewModel.dialog?.kind.content(viewModel: viewModel)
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
                shakes: true,
                isProminent: true
            )
        case .nudgeFailed:
            return .saveFailure(onClose: viewModel.closeDialog, onRetry: viewModel.retryNudge)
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

#Preview("화이트") {
    DoseSheetPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    DoseSheetPreview()
        .preferredColorScheme(.dark)
}

/// 시안의 놓친 귀약(R0)에서 시작한다. 시트 안에서 건너뛰기 시트와 기록 시트로 넘어갈 수 있다.
private struct DoseSheetPreview: View {
    @State private var viewModel: TodayViewModel = {
        let clock = FixedClock(MockData.designTime)
        let family = Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: [])
        let repository = TodayRepository(api: MockApiClient(clock: clock))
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
                viewModel.rowTapped(MockData.ID.doseEarDrop)
            }
    }
}
