import SwiftUI
import YakCore
import YakDesign

/// G7-StarPets. 별이 된 아이들의 프로필, 지난 기록(#31), 되돌리기(PET-7, PET-10).
struct StarPetsScreen: View {
    @State private var viewModel: StarPetsViewModel
    @State private var dialog: AppDialogContent?
    @State private var reloadKey = 0
    @Environment(ToastCenter.self) private var toastCenter
    @Environment(\.scenePhase) private var scenePhase
    let onBack: () -> Void
    let onPet: (String) -> Void

    init(viewModel: StarPetsViewModel, onBack: @escaping () -> Void, onPet: @escaping (String) -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
        self.onPet = onPet
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: String(localized: "family_tab_star"), onLeading: onBack)
            switch viewModel.loadState {
            case .loading:
                Spacer()
            case .failed:
                FullScreenError(
                    title: String(localized: "load_failed_title"),
                    message: String(localized: "load_failed_message"),
                    retryTitle: String(localized: "common_retry"),
                    onRetry: { reloadKey += 1 }
                )
            case .loaded:
                content
            }
        }
        .background(AppColor.page)
        .toolbar(.hidden, for: .navigationBar)
        .task(id: reloadKey) { await viewModel.load() }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            reloadKey += 1
        }
        .onChange(of: viewModel.restoreTarget) { _, pet in
            dialog = pet.map(restoreDialog)
        }
        .onChange(of: viewModel.toast) { _, toast in
            guard toast != nil, let toast = viewModel.consumeToast() else { return }
            toastCenter.show(toast.item { [viewModel] in viewModel.retryLastAction() })
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("StarPetsScreen")
        .appDialog(item: $dialog)
    }

    @ViewBuilder private var content: some View {
        if viewModel.items.isEmpty {
            EmptyState(mood: .sleep, title: String(localized: "star_pets_empty"))
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            ScrollView {
                VStack(spacing: Space.s12) {
                    Text("star_pets_message")
                        .appFont(AppFont.sub14)
                        .foregroundStyle(AppColor.sub)
                        .multilineTextAlignment(.center)
                        .padding(.vertical, Space.s12)
                    LazyVStack(spacing: Space.s12) {
                        ForEach(viewModel.items) { item in
                            StarPetCard(
                                item: item,
                                isLeader: viewModel.isLeader,
                                isBusy: viewModel.isBusy,
                                onOpen: { onPet(item.id) },
                                onRestore: { viewModel.requestRestore(item.pet) }
                            )
                        }
                    }
                    Text("star_pets_note")
                        .appFont(AppFont.waitNote)
                        .foregroundStyle(AppColor.hint)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(.horizontal, Space.screen)
                .padding(.bottom, Space.s28)
            }
        }
    }

    private func restoreDialog(_ pet: Pet) -> AppDialogContent {
        AppDialogContent(
            icon: PetIcon(rawValue: pet.icon).map(AppDialogIcon.pet),
            title: String(localized: "star_pets_restore_title \(Josa.attach(pet.name, .eulReul))"),
            message: String(localized: "star_pets_restore_message \(Josa.attach(pet.name, .iGa))"),
            actions: .pair(
                cancel: AppDialogButton(String(localized: "common_cancel"), kind: .secondary) {
                    viewModel.restoreTarget = nil
                },
                confirm: AppDialogButton(String(localized: "star_pets_restore"), kind: .primary) {
                    viewModel.confirmRestore()
                }
            )
        )
    }
}

private struct StarPetCard: View {
    let item: StarPetItem
    let isLeader: Bool
    let isBusy: Bool
    let onOpen: () -> Void
    let onRestore: () -> Void

    var body: some View {
        AppCard {
            VStack(spacing: 0) {
                ListRow(
                    title: item.pet.name,
                    subtitle: item.subtitle,
                    showsDivider: false,
                    action: onOpen,
                    leading: { PetAvatar(icon: PetIcon(rawValue: item.pet.icon) ?? .dog1) }
                )
                HStack(spacing: Space.s10) {
                    // 지난 기록 화면은 기록 달력(#31)에서 연다. 그 전에는 누를 것이 없다.
                    AppButton(String(localized: "star_pets_history"), kind: .secondary) {}
                    if isLeader {
                        AppButton(String(localized: "star_pets_restore"), kind: .ghost, action: onRestore)
                            .disabled(isBusy)
                    }
                }
            }
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        StarPetsScreen(viewModel: .preview, onBack: {}, onPet: { _ in })
            .toastHost(ToastCenter())
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        StarPetsScreen(viewModel: .preview, onBack: {}, onPet: { _ in })
            .toastHost(ToastCenter())
            .preferredColorScheme(.dark)
    }

    extension StarPetsViewModel {
        static var preview: StarPetsViewModel {
            StarPetsViewModel(familyId: MockData.ID.family, pets: PetRepository(api: MockApiClient()))
        }
    }
#endif
