import SwiftUI

/// 복용 줄의 상태 (14-components.md 2절의 7개와 기록 탭의 `upcoming`)
public enum DoseRowState: Equatable, Sendable {
    /// 기록 가능 시각 전. `availableFromText`는 `오후 9:00`
    case wait(availableFromText: String)
    /// 기록 가능, 예정 시각 전
    case ready
    /// 예정 시각이 지남(잔소리 가능)
    case due
    /// 놓침, 아직 기록할 수 있음
    case miss
    /// 먹임. 탈퇴한 회원이면 `memberIcon`이 없다
    case done(memberIcon: MemberIcon?, memberName: String, timeText: String)
    /// 건너뜀. 누가 언제 건너뛰었는지와 사유(DOSE-15)
    case skip(memberIcon: MemberIcon?, memberName: String, timeText: String, reason: String?)
    /// 놓침, 자정이 지나 닫힘
    case closed
    /// 기록 탭: 아직 놓침이 아닌 기록 없는 복용. 오른쪽이 비어 있다(#31 AC-12)
    case upcoming
}

/// 먹였어요 완료 효과의 종류 (12-motion 3절)
public enum DoseRowEffectKind: Equatable, Sendable {
    /// 평소: 배지 양옆의 발도장(M3b)
    case paw
    /// 그날 마지막 약: 배지 위로 튀어나오는 마스코트(M3c)
    case mascot
}

/// 먹였어요 완료 효과 한 번. `id`가 새 값이 될 때마다 효과를 한 번 그린다.
public struct DoseRowEffect: Equatable, Sendable {
    public let id: Int
    public let kind: DoseRowEffectKind

    public init(id: Int, kind: DoseRowEffectKind) {
        self.id = id
        self.kind = kind
    }
}

/// 복용 줄에 그릴 값. 모델이 아니라 화면이 만든 값이다(architecture.md 의존 방향).
public struct DoseRowItem: Identifiable, Equatable, Sendable {
    public let id: String
    public let petIcon: PetIcon
    public let petName: String
    public let medicineName: String
    /// 예정 시각 `오후 8:00`
    public let timeText: String
    public let state: DoseRowState

    public init(
        id: String,
        petIcon: PetIcon,
        petName: String,
        medicineName: String,
        timeText: String,
        state: DoseRowState
    ) {
        self.id = id
        self.petIcon = petIcon
        self.petName = petName
        self.medicineName = medicineName
        self.timeText = timeText
        self.state = state
    }
}

/// 상태에서 정한 줄 오른쪽의 모양과 읽을 문장
struct DoseRowLayout: Equatable {
    enum Trailing: Equatable {
        case empty
        case waitNote(first: String, second: String)
        case actions(showsNudge: Bool, giveKind: ButtonKind)
        case badge(kind: StatusBadgeKind, text: String, icon: AppIcon?, detail: Detail?)
    }

    enum Detail: Equatable {
        case member(icon: MemberIcon?, name: String, timeText: String)
    }

    let trailing: Trailing
    let showsMissedPrefix: Bool
    /// `놓침 · `
    let missedPrefix: String
    let subtitle: String
    /// 배지 아래 줄: `누나 · 오후 8:09`
    let detailText: String?
    /// 건너뛴 사유. `detailText` 아래 줄이다
    let reasonText: String?
    let accessibilityText: String

    /// 크로스페이드를 고르는 오른쪽 영역의 종류
    enum TrailingKind: Equatable {
        case empty, waitNote, actions, badge
    }

    var trailingKind: TrailingKind {
        switch trailing {
        case .empty: .empty
        case .waitNote: .waitNote
        case .actions: .actions
        case .badge: .badge
        }
    }

    /// 오른쪽 영역이 이 상태로 바뀔 때의 크로스페이드 시간. 먹임이 되면 0.12초(M1 ③),
    /// 되돌리기로 버튼이 돌아오거나 놓침이 되면 0.25초(M2, M8)다.
    var swapDuration: Double {
        trailingKind == .badge ? Motion.swap : ComponentMotion.rowSwap
    }

    /// 동작 줄이기면 반짝이지 않는다(12-motion 3절).
    static func flashes(reduceMotion: Bool) -> Bool {
        !reduceMotion
    }

    var hasActions: Bool {
        if case .actions = trailing {
            return true
        }
        return false
    }

    init(item: DoseRowItem) {
        subtitle = "\(item.petName) · \(item.timeText)"
        showsMissedPrefix = item.state == .miss
        missedPrefix = "\(DesignText.doseMissed) · "
        let status: [String]
        switch item.state {
        case let .wait(from):
            trailing = .waitNote(first: DesignText.doseWaitFrom(from), second: DesignText.doseWaitRecord)
            status = ["\(DesignText.doseWaitFrom(from)) \(DesignText.doseWaitRecord)"]
        case .ready:
            trailing = .actions(showsNudge: false, giveKind: .primary)
            status = []
        case .due:
            trailing = .actions(showsNudge: true, giveKind: .primary)
            status = []
        case .miss:
            trailing = .actions(showsNudge: true, giveKind: .tint)
            status = [DesignText.doseMissed]
        case let .done(icon, name, time):
            trailing = .badge(
                kind: .done,
                text: DesignText.badgeDone,
                icon: .check,
                detail: .member(icon: icon, name: name, timeText: time)
            )
            status = [DesignText.badgeDone, name, time]
        case let .skip(icon, name, time, reason):
            trailing = .badge(
                kind: .skip,
                text: DesignText.badgeSkip,
                icon: .skip,
                detail: .member(icon: icon, name: name, timeText: time)
            )
            status = [DesignText.badgeSkip, name, time] + (reason.map { [$0] } ?? [])
        case .closed:
            trailing = .badge(kind: .miss, text: DesignText.badgeMiss, icon: nil, detail: nil)
            status = [DesignText.badgeMiss]
        case .upcoming:
            trailing = .empty
            status = []
        }
        if case let .badge(_, _, _, .member(_, name, time)) = trailing {
            detailText = "\(name) · \(time)"
        } else {
            detailText = nil
        }
        if case let .skip(_, _, _, reason) = item.state {
            reasonText = reason
        } else {
            reasonText = nil
        }
        accessibilityText = ([item.medicineName, item.petName, item.timeText] + status).joined(separator: ", ")
    }
}

/// 복용 줄 (14-components.md 2절). 줄을 누르면 `onTap`(R0 시트), 먹였어요는 `onGive`, 종은 `onNudge`.
/// 큰 글자에서는 오른쪽 영역이 줄 아래로 내려가고 버튼이 꽉 찬 너비가 된다.
/// 오른쪽 영역은 0.12초 크로스페이드로 바뀐다(M1). `effect`가 새 값이면 줄이 초록으로 한 번 옅게 반짝이고
/// 발도장(M3b)이나 마스코트(M3c)를 그린다. 동작 줄이기면 반짝임과 효과 없이 0.15초 페이드다.
public struct DoseRow: View {
    private let dose: DoseRowItem
    private let layout: DoseRowLayout
    private let effect: DoseRowEffect?
    /// 없으면 줄을 누를 수 없다(기록 탭)
    private let onTap: (() -> Void)?
    private let onGive: () -> Void
    private let onNudge: () -> Void
    @State private var pawCount = 0
    @State private var mascotCount = 0
    @State private var flashCount = 0
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.recordingDisabled) private var recordingDisabled

    public init(
        dose: DoseRowItem,
        effect: DoseRowEffect? = nil,
        onTap: (() -> Void)? = nil,
        onGive: @escaping () -> Void = {},
        onNudge: @escaping () -> Void = {}
    ) {
        self.dose = dose
        layout = DoseRowLayout(item: dose)
        self.effect = effect
        self.onTap = onTap
        self.onGive = onGive
        self.onNudge = onNudge
    }

    public var body: some View {
        Group {
            if dynamicTypeSize >= .xxLarge {
                VStack(alignment: .leading, spacing: Space.s10) {
                    summary
                    effectTrailing(stacked: true)
                        .padding(.leading, layout.hasActions ? 0 : Size.petAvatarRow + Space.s12)
                }
            } else {
                HStack(spacing: Space.s12) {
                    summary
                    effectTrailing(stacked: false)
                }
            }
        }
        .padding(.vertical, Space.rowVertical)
        .background { flash }
        .onChange(of: effect) { _, new in
            guard let new else { return }
            flashCount += 1
            switch new.kind {
            case .paw: pawCount += 1
            case .mascot: mascotCount += 1
            }
        }
    }

    /// 오른쪽 영역과 그 위에 얹는 완료 효과. 영역이 바뀌어도 효과의 자리는 그대로다.
    private func effectTrailing(stacked: Bool) -> some View {
        let draws = MotionRule.moves(reduceMotion: reduceMotion)
        return ZStack {
            trailing(stacked: stacked)
                .transition(.opacity)
                .id(layout.trailingKind)
        }
        .animation(
            Motion.resolve(Motion.swapCurve(layout.swapDuration), reduceMotion: reduceMotion),
            value: layout.trailing
        )
        // M1 ③ 방금 기록한 배지의 체크를 0.3초에 긋는다. 동작 줄이기면 다 그린 채로 페이드만 한다
        .keyframeAnimator(initialValue: CGFloat(1), trigger: flashCount) { content, progress in
            content.environment(\.badgeCheckProgress, draws ? progress : 1)
        } keyframes: { _ in
            MoveKeyframe(0)
            CubicKeyframe(1, duration: ComponentMotion.checkDraw)
        }
        .overlay { PawBurst(trigger: pawCount) }
        .overlay(alignment: .top) { DoneMascotPop(trigger: mascotCount) }
    }

    /// M1 ② 줄이 초록으로 한 번 옅게 반짝인다.
    @ViewBuilder
    private var flash: some View {
        if DoseRowLayout.flashes(reduceMotion: reduceMotion) {
            RoundedRectangle(cornerRadius: Radius.field, style: .continuous)
                .fill(AppColor.doneBg)
                .keyframeAnimator(initialValue: 0.0, trigger: flashCount) { content, value in
                    content.opacity(value)
                } keyframes: { _ in
                    LinearKeyframe(ComponentMotion.rowFlashOpacity, duration: Motion.swap)
                    LinearKeyframe(0, duration: Motion.normal)
                }
                .padding(.horizontal, -Space.s8)
                .accessibilityHidden(true)
        }
    }

    /// 아바타와 약 이름, 보조 줄. 누르면 줄 메뉴를 연다.
    @ViewBuilder
    private var summary: some View {
        if let onTap {
            Button(action: onTap) {
                summaryContent
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityLabel(layout.accessibilityText)
        } else {
            summaryContent
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(layout.accessibilityText)
        }
    }

    private var summaryContent: some View {
        HStack(spacing: Space.s12) {
            PetAvatar(icon: dose.petIcon)
            VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                Text(dose.medicineName)
                    .appFont(AppFont.listTitle)
                    .foregroundStyle(AppColor.text)
                subtitle
                // 먹임·건너뜀의 누가·언제, 사유는 보조 줄 아래에 둔다(H2-DoseDone).
                if case let .badge(_, _, _, detail?) = layout.trailing, let detailText = layout.detailText {
                    detailView(detail, text: detailText)
                        .padding(.top, ComponentSize.hairlineGap)
                }
                if let reason = layout.reasonText {
                    Text(reason)
                        .appFont(AppFont.sub14)
                        .foregroundStyle(AppColor.sub)
                }
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
        }
        .contentShape(Rectangle())
    }

    private var subtitle: some View {
        HStack(spacing: 0) {
            if layout.showsMissedPrefix {
                Text(layout.missedPrefix)
                    .appFont(AppFont.timeHeader)
                    .foregroundStyle(AppColor.miss)
            }
            Text(layout.subtitle)
                .appFont(AppFont.sub14)
                .foregroundStyle(AppColor.sub)
        }
    }

    @ViewBuilder
    private func trailing(stacked: Bool) -> some View {
        switch layout.trailing {
        case .empty:
            EmptyView()
        case let .waitNote(first, second):
            VStack(alignment: stacked ? .leading : .trailing, spacing: 0) {
                Text(first)
                Text(second)
            }
            .appFont(AppFont.waitNote)
            .foregroundStyle(AppColor.hint)
            .multilineTextAlignment(stacked ? .leading : .trailing)
            .accessibilityHidden(true)
            .onTapGesture { onTap?() }
        case let .actions(showsNudge, giveKind):
            HStack(spacing: Space.s6) {
                if showsNudge {
                    nudgeButton
                }
                giveButton(kind: giveKind, fill: stacked)
            }
        case let .badge(kind, text, icon, _):
            StatusBadge(text, kind: kind, icon: icon)
                .accessibilityHidden(true)
                .onTapGesture { onTap?() }
        }
    }

    private var nudgeButton: some View {
        Button(action: onNudge) {
            AppIcon.bell.image(size: ComponentSize.nudgeIcon)
                .foregroundStyle(AppColor.sub)
                .frame(width: Size.touch, height: Size.touch)
                .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.doseButton, style: .continuous))
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityLabel(DesignText.doseNudge)
    }

    /// 줄 안 먹였어요: 보이는 칸은 위아래 11 좌우 16이고, 누를 곳은 44를 지킨다.
    private func giveButton(kind: ButtonKind, fill: Bool) -> some View {
        Button(action: onGive) {
            Text(DesignText.doseGive)
                .appFont(AppFont.buttonInline)
                .foregroundStyle(recordingDisabled ? AppColor.hint : kind.foreground)
                .padding(ComponentInset.doseGive)
                .frame(maxWidth: fill ? .infinity : nil)
                .background(
                    recordingDisabled ? AppColor.line : kind.background,
                    in: RoundedRectangle(cornerRadius: Radius.doseButton, style: .continuous)
                )
                .frame(minHeight: Size.touch)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .disabled(recordingDisabled)
        .accessibilityLabel(DesignText.doseGive)
    }

    @ViewBuilder
    private func detailView(_ detail: DoseRowLayout.Detail, text: String) -> some View {
        switch detail {
        case let .member(icon, _, _):
            HStack(spacing: Space.s4) {
                MemberAvatar(icon: icon, size: ComponentSize.memberInline)
                Text(text)
            }
            .appFont(AppFont.sub14)
            .foregroundStyle(AppColor.sub)
        }
    }
}

#Preview("화이트") {
    DoseRowPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    DoseRowPreview()
        .preferredColorScheme(.dark)
}

private struct DoseRowPreview: View {
    private let states: [DoseRowState] = [
        .wait(availableFromText: "오후 9:00"), .ready, .due, .miss,
        .done(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09"),
        .skip(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09", reason: "병원에서 쉬래요"),
        .closed,
    ]

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                ForEach(states.indices, id: \.self) { index in
                    DoseRow(
                        dose: DoseRowItem(
                            id: "\(index)",
                            petIcon: .dog1,
                            petName: "콩이",
                            medicineName: "심장약 0.5정",
                            timeText: "오후 8:00",
                            state: states[index]
                        ),
                        onTap: {},
                        onGive: {},
                        onNudge: {}
                    )
                }
            }
            .padding(.horizontal, Space.screen)
        }
        .background(AppColor.page)
    }
}
