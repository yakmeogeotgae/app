import SwiftUI
import YakCore
import YakDesign

/// G3-PetProfile. 읽기 전용이면 `저장`, 먹는 약, 가족장 절이 없다(#64 AC-14).
struct PetProfileScreen: View {
    @State private var viewModel: PetProfileViewModel
    @State private var dialog: AppDialogContent?
    @State private var reloadKey = 0
    @Environment(ToastCenter.self) private var toastCenter
    @Environment(\.scenePhase) private var scenePhase
    let onBack: () -> Void
    let onMedication: (String) -> Void

    init(
        viewModel: PetProfileViewModel,
        onBack: @escaping () -> Void,
        onMedication: @escaping (String) -> Void
    ) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
        self.onMedication = onMedication
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(
                title: viewModel.title,
                onLeading: onBack,
                actionTitle: viewModel.isReadOnly ? nil : String(localized: "pet_profile_save"),
                isActionEnabled: viewModel.canSave,
                onAction: viewModel.save
            )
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
                PetProfileContent(viewModel: viewModel, onMedication: onMedication)
            }
        }
        .background(AppColor.page)
        .toolbar(.hidden, for: .navigationBar)
        .task(id: reloadKey) { await viewModel.load() }
        // 서버에 보낸 저장, 보내기, 삭제는 멈추지 않는다. 늦은 결과는 이 화면이 맨 위일 때만 닫는다
        .onDisappear { viewModel.cancel() }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            reloadKey += 1
        }
        .onChange(of: viewModel.dialog, initial: true) { _, new in
            dialog = new.map(content)
        }
        .onChange(of: viewModel.toast) { _, toast in
            guard toast != nil, let toast = viewModel.consumeToast() else { return }
            toastCenter.show(toast.item { [viewModel] in viewModel.retryLastAction() })
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("PetProfileScreen")
        .appDialog(item: $dialog)
    }

    /// Z2 (10-exceptions 3절·7절)
    private func content(_ dialog: PetProfileDialog) -> AppDialogContent {
        let name = viewModel.pet?.name ?? ""
        let species = viewModel.pet?.species.displayName ?? ""
        let object = Josa.attach(name, .eulReul)
        let cancel = AppDialogButton(String(localized: "common_cancel"), kind: .secondary) {
            viewModel.dialog = nil
        }
        let ok = AppDialogButton(String(localized: "common_ok"), kind: .primary) { viewModel.dialog = nil }
        switch dialog {
        case .confirmStar:
            return AppDialogContent(
                icon: viewModel.pet.flatMap { PetIcon(rawValue: $0.icon) }.map(AppDialogIcon.pet),
                title: String(localized: "pet_star_title \(object) \(species)"),
                message: String(localized: "pet_star_message \(name)"),
                actions: .pair(cancel: cancel, confirm: AppDialogButton(
                    String(localized: "pet_star_confirm"), kind: .dark
                ) { viewModel.confirmStar() })
            )
        case .confirmDelete:
            return AppDialogContent(
                title: String(localized: "pet_delete_title \(object)"),
                message: String(localized: "pet_delete_message"),
                actions: .pair(cancel: cancel, confirm: AppDialogButton(
                    String(localized: "pet_delete"), kind: .dangerSolid
                ) { viewModel.confirmDelete() })
            )
        case .cannotDelete:
            return AppDialogContent(
                title: String(localized: "pet_cannot_delete_title"),
                message: String(localized: "pet_cannot_delete_message \(name) \(species)"),
                actions: .single(ok)
            )
        case .saveFailure:
            return .saveFailure(
                onClose: { viewModel.dialog = nil },
                onRetry: { viewModel.dialog = nil; viewModel.save() }
            )
        }
    }
}

private struct PetProfileContent: View {
    let viewModel: PetProfileViewModel
    let onMedication: (String) -> Void

    private let speciesItems = PetSpecies.allCases.map { SegmentedItem(id: $0, title: $0.displayName) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                PetProfileForm(viewModel: viewModel, speciesItems: speciesItems)
                    .disabled(viewModel.isReadOnly)
                if viewModel.showsMedications {
                    PetSectionTitle(viewModel.medicationsTitle)
                    LazyVStack(spacing: 0) {
                        ForEach(viewModel.medicationRows) { row in
                            ListRow(
                                title: row.title,
                                subtitle: row.subtitle,
                                showsDivider: row.id != viewModel.medicationRows.last?.id,
                                action: {
                                    if let id = row.medicationId {
                                        onMedication(id)
                                    } else {
                                        viewModel.expandMedications()
                                    }
                                },
                                leading: { RowIcon(icon: .pill, color: AppColor.accent) }
                            )
                        }
                    }
                }
                if viewModel.showsLeaderSection {
                    PetSectionTitle(String(localized: "pet_leader_only"))
                    ListRow(
                        title: viewModel.starTitle,
                        subtitle: String(localized: "pet_star_note"),
                        action: viewModel.starTapped,
                        leading: { RowIcon(icon: .star, color: AppColor.sub) }
                    )
                    .accessibilityIdentifier("PetStarRow")
                    ListRow(
                        title: String(localized: "pet_delete"),
                        titleColor: viewModel.canDelete ? AppColor.miss : AppColor.hint,
                        subtitle: viewModel.canDelete ? nil : String(localized: "pet_delete_blocked_note"),
                        showsChevron: viewModel.canDelete,
                        showsDivider: false,
                        action: viewModel.deleteTapped,
                        leading: {
                            RowIcon(icon: .trash, color: viewModel.canDelete ? AppColor.miss : AppColor.hint)
                        }
                    )
                    .accessibilityIdentifier("PetDeleteRow")
                }
            }
            .padding(.horizontal, Space.screen)
            .padding(.bottom, Space.s28)
        }
        .scrollDismissesKeyboard(.interactively)
    }
}

private struct PetProfileForm: View {
    @Bindable var viewModel: PetProfileViewModel
    let speciesItems: [SegmentedItem<PetSpecies>]

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            PetFieldLabel("pet_species_label")
                .padding(.top, Space.s12)
            Segmented(items: speciesItems, selection: $viewModel.species)
                .padding(.bottom, Space.s14)
            PetFieldLabel("pet_icon_label")
            PetIconRow(icons: viewModel.icons, selection: $viewModel.selectedIcon)
                .padding(.bottom, Space.s8)
            AppTextField(
                label: String(localized: "pet_name_label"),
                text: Binding(get: { viewModel.name.text }, set: { viewModel.name.text = $0 }),
                error: viewModel.errorMessage,
                limit: viewModel.name.maxLength,
                count: viewModel.name.count
            )
            .accessibilityIdentifier("PetNameField")
        }
    }
}

private struct PetSectionTitle: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .appFont(AppFont.sectionTitle)
            .foregroundStyle(AppColor.text)
            .accessibilityAddTraits(.isHeader)
            .padding(.top, Space.s20)
            .padding(.bottom, Space.s4)
    }
}

extension PetToast {
    func item(retry action: @escaping () -> Void) -> AppToastItem {
        AppToastItem(
            icon: retry ? .cloudOff : .check,
            message: message,
            action: retry ? AppToastAction(title: String(localized: "common_retry"), handler: action) : nil
        )
    }
}

#if DEBUG
    #Preview("화이트") {
        PetProfileScreen(viewModel: .preview, onBack: {}, onMedication: { _ in })
            .toastHost(ToastCenter())
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        PetProfileScreen(viewModel: .preview, onBack: {}, onMedication: { _ in })
            .toastHost(ToastCenter())
            .preferredColorScheme(.dark)
    }

    extension PetProfileViewModel {
        static var preview: PetProfileViewModel {
            PetProfileViewModel(
                family: Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: []),
                petId: MockData.ID.kongi,
                readOnly: false,
                pets: PetRepository(api: MockApiClient()),
                clock: SystemClock(),
                errorDelay: {},
                onExit: { _ in }
            )
        }
    }
#endif
