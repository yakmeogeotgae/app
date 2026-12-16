import SwiftUI

/// 다이얼로그 위의 아이콘 (Z1): 회원 아이콘, 반려동물 아이콘, soft 칸 안의 아이콘
public enum AppDialogIcon: Equatable, Sendable {
    case member(MemberIcon)
    case pet(PetIcon)
    case symbol(AppIcon)
    /// tint 칸의 accent 아이콘(Z6d 강제 업데이트)
    case accentSymbol(AppIcon)
}

/// 다이얼로그 버튼 하나
public struct AppDialogButton {
    public let title: String
    public let kind: ButtonKind
    public let action: () -> Void

    public init(_ title: String, kind: ButtonKind, action: @escaping () -> Void = {}) {
        self.title = title
        self.kind = kind
        self.action = action
    }
}

/// 다이얼로그 버튼은 두 개까지다. 둘이면 같은 너비이고 왼쪽이 그만두기다(10-exceptions-and-copy.md 0절).
public enum AppDialogActions {
    case single(AppDialogButton)
    case pair(cancel: AppDialogButton, confirm: AppDialogButton)
}

/// 다이얼로그에 그릴 값
public struct AppDialogContent: Identifiable {
    public let id = UUID()
    public let icon: AppDialogIcon?
    public let title: String
    public let message: String
    public let actions: AppDialogActions
    /// 나타난 뒤 좌우로 흔들고 햅틱 warning을 울린다(12-motion M4, 409 동시 기록)
    public let shakes: Bool
    /// 버튼 54, 회원 아이콘 44(App-6 동시 기록)
    public let isProminent: Bool

    public init(
        icon: AppDialogIcon? = nil,
        title: String,
        message: String,
        actions: AppDialogActions,
        shakes: Bool = false,
        isProminent: Bool = false
    ) {
        self.icon = icon
        self.title = title
        self.message = message
        self.actions = actions
        self.shakes = shakes
        self.isProminent = isProminent
    }
}

public extension View {
    /// 다이얼로그 (14-components.md 7절). 시스템 `alert` 대신 직접 그린 카드를 overlay 위에 띄운다.
    /// 0.2초에 0.95→1배와 페이드로 나타나고, 바깥을 눌러도 닫히지 않는다. 버튼을 누르면 그 행동을 부르고 닫는다.
    /// 화면 전체를 덮도록 화면의 맨 바깥에 단다.
    func appDialog(item: Binding<AppDialogContent?>) -> some View {
        modifier(AppDialogModifier(item: item))
    }
}

private struct AppDialogModifier: ViewModifier {
    @Binding var item: AppDialogContent?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        content
            .overlay {
                ZStack {
                    if let dialog = item {
                        AppColor.overlay
                            .ignoresSafeArea()
                            .contentShape(Rectangle())
                            .onTapGesture {}
                            .accessibilityHidden(true)
                            .transition(.opacity)
                        AppDialogCard(content: dialog) { button in
                            item = nil
                            button.action()
                        }
                        .modifier(DialogShake(isActive: dialog.shakes))
                        .id(dialog.id)
                        .padding(.horizontal, Space.s28)
                        .transition(cardTransition)
                        .accessibilityElement(children: .contain)
                        .accessibilityAddTraits(.isModal)
                        .accessibilityIdentifier("AppDialog")
                    }
                }
                .animation(animation, value: item?.id)
            }
    }

    private var cardTransition: AnyTransition {
        AppEntrance.dialog(reduceMotion: reduceMotion).transition
    }

    private var animation: Animation {
        Motion.resolve(
            item == nil ? Motion.exit(Motion.reducedFade) : Motion.enter(Motion.fast),
            reduceMotion: reduceMotion
        )
    }
}

/// M4: 0.2초 등장이 끝나면 햅틱 warning과 함께 좌우로 0.3초 흔든다. 동작 줄이기면 햅틱만 울린다.
private struct DialogShake: ViewModifier {
    let isActive: Bool
    @State private var trigger = 0

    func body(content: Content) -> some View {
        content
            .shake(trigger: trigger)
            .task {
                guard isActive else { return }
                do {
                    try await Task.sleep(for: .seconds(Motion.fast))
                } catch {
                    return
                }
                Haptic.warning.play()
                trigger += 1
            }
    }
}

/// 다이얼로그 카드. 좌우 28 여백 안, 모서리 24, 안쪽 24·20·18.
/// 아이콘(선택) · 제목 19/800 · 본문 14.5 sub · 버튼.
struct AppDialogCard: View {
    let content: AppDialogContent
    let onButton: (AppDialogButton) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s8) {
            if let icon = content.icon {
                iconView(icon)
                    .padding(.bottom, Space.s8)
                    .accessibilityHidden(true)
            }
            Text(content.title)
                .appFont(AppFont.sheetTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
            Text(content.message)
                .appFont(AppFont.dialogBody)
                .foregroundStyle(AppColor.sub)
            buttons
                .padding(.top, Space.s12)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(ComponentInset.dialog)
        .background(AppColor.sheet, in: RoundedRectangle(cornerRadius: Radius.dialog, style: .continuous))
        .compositingGroup() // 그림자를 카드 바깥에만 한 번 그린다(버튼과 글자마다 번지지 않게).
        .appShadow()
    }

    @ViewBuilder
    private var buttons: some View {
        switch content.actions {
        case let .single(button):
            AppButton(button.title, kind: button.kind, size: content.isProminent ? .large : .small) {
                onButton(button)
            }
        case let .pair(cancel, confirm):
            HStack(spacing: Space.s10) {
                AppButton(cancel.title, kind: cancel.kind, size: .small) { onButton(cancel) }
                AppButton(confirm.title, kind: confirm.kind, size: .small) { onButton(confirm) }
            }
        }
    }

    @ViewBuilder
    private func iconView(_ icon: AppDialogIcon) -> some View {
        switch icon {
        case let .member(member):
            MemberAvatar(
                icon: member,
                size: content.isProminent ? ComponentSize.dialogProminentIcon : ComponentSize.dialogIcon
            )
        case let .pet(pet):
            PetAvatar(icon: pet, size: ComponentSize.dialogIcon)
        case let .symbol(symbol):
            symbolBox(symbol, color: AppColor.sub, background: AppColor.soft)
        case let .accentSymbol(symbol):
            symbolBox(symbol, color: AppColor.accent, background: AppColor.tint)
        }
    }

    private func symbolBox(_ symbol: AppIcon, color: Color, background: Color) -> some View {
        symbol.image()
            .foregroundStyle(color)
            .frame(width: ComponentSize.dialogSymbolBox, height: ComponentSize.dialogSymbolBox)
            .background(background, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
    }
}

#Preview("화이트") {
    DialogPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    DialogPreview()
        .preferredColorScheme(.dark)
}

private struct DialogPreview: View {
    @State private var dialog: AppDialogContent? = AppDialogContent(
        title: "기록을 취소할까요?",
        message: "콩이 심장약 1정 (오전 8:00) 기록을 지워요. 가족에게 기록이 취소됐다고 알려요.",
        actions: .pair(
            cancel: AppDialogButton("그만두기", kind: .secondary),
            confirm: AppDialogButton("기록 취소", kind: .dark)
        )
    )

    var body: some View {
        AppColor.page
            .ignoresSafeArea()
            .appDialog(item: $dialog)
    }
}
