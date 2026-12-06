import SwiftUI

/// 복용 줄의 상태 7개 (14-components.md 2절)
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
    /// 건너뜀
    case skip(reason: String?)
    /// 놓침, 자정이 지나 닫힘
    case closed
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
        case waitNote(first: String, second: String)
        case actions(showsNudge: Bool, giveKind: ButtonKind)
        case badge(kind: StatusBadgeKind, text: String, icon: AppIcon?, detail: Detail?)
    }

    enum Detail: Equatable {
        case member(icon: MemberIcon?, name: String, timeText: String)
        case reason(String)
    }

    let trailing: Trailing
    let showsMissedPrefix: Bool
    /// `놓침 · `
    let missedPrefix: String
    let subtitle: String
    /// 배지 아래 줄: `누나 · 오후 8:09` 또는 건너뛴 사유
    let detailText: String?
    let accessibilityText: String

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
        case let .skip(reason):
            trailing = .badge(kind: .skip, text: DesignText.badgeSkip, icon: .skip, detail: reason.map(Detail.reason))
            status = [DesignText.badgeSkip] + (reason.map { [$0] } ?? [])
        case .closed:
            trailing = .badge(kind: .miss, text: DesignText.badgeMiss, icon: nil, detail: nil)
            status = [DesignText.badgeMiss]
        }
        switch trailing {
        case let .badge(_, _, _, .member(_, name, time)): detailText = "\(name) · \(time)"
        case let .badge(_, _, _, .reason(reason)): detailText = reason
        default: detailText = nil
        }
        accessibilityText = ([item.medicineName, item.petName, item.timeText] + status).joined(separator: ", ")
    }
}

/// 복용 줄 (14-components.md 2절). 줄을 누르면 `onTap`(R0 시트), 먹였어요는 `onGive`, 종은 `onNudge`.
/// 큰 글자에서는 오른쪽 영역이 줄 아래로 내려가고 버튼이 꽉 찬 너비가 된다.
public struct DoseRow: View {
    private let dose: DoseRowItem
    private let layout: DoseRowLayout
    private let onTap: () -> Void
    private let onGive: () -> Void
    private let onNudge: () -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    public init(
        dose: DoseRowItem,
        onTap: @escaping () -> Void,
        onGive: @escaping () -> Void,
        onNudge: @escaping () -> Void
    ) {
        self.dose = dose
        layout = DoseRowLayout(item: dose)
        self.onTap = onTap
        self.onGive = onGive
        self.onNudge = onNudge
    }

    public var body: some View {
        Group {
            if dynamicTypeSize >= .xxLarge {
                VStack(alignment: .leading, spacing: Space.s10) {
                    summary
                    trailing(stacked: true)
                        .padding(.leading, layout.hasActions ? 0 : Size.petAvatarRow + Space.s12)
                }
            } else {
                HStack(spacing: Space.s12) {
                    summary
                    trailing(stacked: false)
                }
            }
        }
        .padding(.vertical, Space.rowVertical)
    }

    /// 아바타와 약 이름, 보조 줄. 누르면 줄 메뉴를 연다.
    private var summary: some View {
        Button(action: onTap) {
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
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityLabel(layout.accessibilityText)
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
        case let .waitNote(first, second):
            VStack(alignment: stacked ? .leading : .trailing, spacing: 0) {
                Text(first)
                Text(second)
            }
            .appFont(AppFont.waitNote)
            .foregroundStyle(AppColor.hint)
            .multilineTextAlignment(stacked ? .leading : .trailing)
            .accessibilityHidden(true)
            .onTapGesture(perform: onTap)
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
                .onTapGesture(perform: onTap)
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
                .foregroundStyle(kind.foreground)
                .padding(ComponentInset.doseGive)
                .frame(maxWidth: fill ? .infinity : nil)
                .background(kind.background, in: RoundedRectangle(cornerRadius: Radius.doseButton, style: .continuous))
                .frame(minHeight: Size.touch)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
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
        case .reason:
            Text(text)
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
        .skip(reason: "병원에서 쉬래요"), .closed,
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
