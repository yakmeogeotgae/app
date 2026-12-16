import SwiftUI
import YakCore
import YakDesign

extension View {
    /// 가족 탭의 구성원 메뉴(G9)와 다이얼로그(Z3)를 탭 바까지 덮어 띄운다(#33).
    func familyTabModals(_ session: FamilyTabSession?) -> some View {
        modifier(FamilyTabModals(session: session))
    }
}

private struct FamilyTabModals: ViewModifier {
    let session: FamilyTabSession?
    @State private var dialog: AppDialogContent?

    func body(content: Content) -> some View {
        content
            .appSheet(isPresented: Binding(
                get: { session?.family.menuMember != nil },
                set: {
                    if !$0 {
                        session?.family.menuMember = nil
                    }
                }
            )) {
                if let viewModel = session?.family, let item = viewModel.menuItem {
                    MemberMenuSheet(
                        item: item,
                        onKick: viewModel.requestKick,
                        onClose: { viewModel.menuMember = nil }
                    )
                }
            }
            .onChange(of: session?.family.dialog, initial: true) { showDialog() }
            .onChange(of: session?.blocked?.unbanTarget, initial: true) { showDialog() }
            .appDialog(item: $dialog)
    }

    private func showDialog() {
        if let viewModel = session?.family, let next = viewModel.dialog {
            dialog = familyDialog(next, viewModel: viewModel)
        } else if let viewModel = session?.blocked, let member = viewModel.unbanTarget {
            dialog = unbanDialog(member, viewModel: viewModel)
        } else {
            dialog = nil
        }
    }

    /// Z3의 내보내기, 새 코드, 가족 삭제 (10-exceptions 2절)
    private func familyDialog(_ dialog: FamilyDialog, viewModel: FamilyViewModel) -> AppDialogContent {
        let cancel = AppDialogButton(String(localized: "common_cancel"), kind: .secondary) {
            viewModel.dismissDialog()
        }
        switch dialog {
        case let .kick(member):
            let name = member.nickname ?? ""
            let subject = Josa.attach(name, .eunNeun)
            let family = Josa.attach(viewModel.familyName, .eulReul)
            let writer = Josa.attach(name, .iGa)
            return AppDialogContent(
                title: String(localized: "kick_title \(Josa.attach(name, .eulReul))"),
                message: String(localized: "kick_message \(subject) \(family) \(writer)"),
                actions: .pair(
                    cancel: cancel,
                    confirm: AppDialogButton(String(localized: "kick_confirm"), kind: .dangerSolid) {
                        viewModel.confirmDialog()
                    }
                )
            )
        case let .newCode(code):
            return AppDialogContent(
                title: String(localized: "family_tab_new_code_title"),
                message: String(localized: "family_tab_new_code_message \(code)"),
                actions: .pair(
                    cancel: cancel,
                    confirm: AppDialogButton(
                        String(localized: "family_tab_invite_new"),
                        kind: .primary
                    ) {
                        viewModel.confirmDialog()
                    }
                )
            )
        case .delete:
            return AppDialogContent(
                title: String(localized: "family_delete_title \(Josa.attach(viewModel.familyName, .eulReul))"),
                message: String(localized: "family_delete_message"),
                actions: .pair(
                    cancel: cancel,
                    confirm: AppDialogButton(String(localized: "family_delete_confirm"), kind: .dangerSolid) {
                        viewModel.confirmDialog()
                    }
                )
            )
        case .hasMembers:
            return AppDialogContent(
                title: String(localized: "family_delete_blocked_title"),
                message: String(localized: "family_delete_blocked_message"),
                actions: .single(AppDialogButton(String(localized: "common_ok"), kind: .primary) {
                    viewModel.dismissDialog()
                })
            )
        }
    }

    /// Z3 차단 풀기 (10-exceptions 2절)
    private func unbanDialog(_ member: BannedMember, viewModel: BlockedViewModel) -> AppDialogContent {
        AppDialogContent(
            title: String(localized: "unban_title \(member.nickname ?? "")"),
            message: String(localized: "unban_message"),
            actions: .pair(
                cancel: AppDialogButton(String(localized: "common_cancel"), kind: .secondary) {
                    viewModel.dismissDialog()
                },
                confirm: AppDialogButton(String(localized: "blocked_unban"), kind: .primary) {
                    viewModel.confirmUnban()
                }
            )
        )
    }
}
