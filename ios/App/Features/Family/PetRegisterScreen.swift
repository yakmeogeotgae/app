import SwiftUI
import YakCore
import YakDesign

/// B3-PetRegister. 종류, 아이콘, 이름을 정한다(PET-3, PET-4, PET-8). `나중에 할게요`로 건너뛴다(PET-11).
/// 가족을 만든 직후에는 뒤로 가기가 없다(spec #18 "AI가 정한 것").
/// 가족 탭에서 열면 뒤로 가기가 있고 `나중에 할게요`가 없다(spec #33 AC-19).
struct PetRegisterScreen: View {
    @State private var viewModel: PetRegisterViewModel
    @State private var dialog: AppDialogContent?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// 있으면 앱 바에 뒤로 가기를 두고 `나중에 할게요`를 숨긴다
    let onBack: (() -> Void)?

    init(viewModel: PetRegisterViewModel, onBack: (() -> Void)? = nil) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
    }

    private static let nameFieldID = "PetNameField"

    private let speciesItems = [
        SegmentedItem(id: PetSpecies.dog, title: String(localized: "pet_species_dog")),
        SegmentedItem(id: PetSpecies.cat, title: String(localized: "pet_species_cat")),
    ]

    var body: some View {
        VStack(spacing: 0) {
            if let onBack {
                AppTopBar(title: "", onLeading: onBack)
            } else {
                AppTopBar(
                    title: "",
                    leading: nil,
                    actionTitle: String(localized: "pet_register_skip"),
                    actionStyle: .sub,
                    onAction: { viewModel.skip() }
                )
                .accessibilityIdentifier("PetRegisterSkip")
            }
            ScrollViewReader { proxy in
                ScrollView {
                    VStack(alignment: .leading, spacing: 0) {
                        PageTitle(
                            String(localized: "pet_register_title"),
                            message: String(localized: "pet_register_message")
                        )
                        .padding(.top, Space.s16)
                        .padding(.bottom, Space.s24)
                        FieldLabel("pet_species_label")
                        Segmented(items: speciesItems, selection: $viewModel.species)
                            .padding(.bottom, Space.s14)
                        FieldLabel("pet_icon_label")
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
                        .id(Self.nameFieldID)
                    }
                    .padding(.horizontal, Space.screen)
                }
                .scrollDismissesKeyboard(.interactively)
                // 오류가 나면 칸 아래 오류 줄이 아래 버튼에 가리지 않게 올린다(AC-15)
                .onChange(of: viewModel.errorMessage) { _, message in
                    guard message != nil else { return }
                    withAnimation(Motion.resolve(Motion.enter(), reduceMotion: reduceMotion)) { proxy.scrollTo(
                        Self.nameFieldID,
                        anchor: .bottom
                    ) }
                }
            }
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "pet_register_submit")) { viewModel.submit() }
                    .disabled(!viewModel.canSubmit)
                    .accessibilityIdentifier("PetRegisterSubmit")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("PetRegisterScreen")
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows ? .saveFailure(onClose: viewModel.dismissSaveFailure, onRetry: viewModel.retry) : nil
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }
}

/// 입력 칸 위 라벨 (14-components 6절 라벨 13/700 sub)
private struct FieldLabel: View {
    let key: LocalizedStringKey

    init(_ key: LocalizedStringKey) {
        self.key = key
    }

    var body: some View {
        Text(key)
            .appFont(AppFont.label)
            .foregroundStyle(AppColor.sub)
            .padding(.bottom, Space.s8)
    }
}

/// 종류의 아이콘 4개. 고른 아이콘은 accent 링(B3).
private struct PetIconRow: View {
    let icons: [String]
    @Binding var selection: String?

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(icons.enumerated()), id: \.element) { index, code in
                if let icon = PetIcon(rawValue: code) {
                    PetIconButton(icon: icon, number: index + 1, isSelected: selection == code) {
                        selection = code
                    }
                    .frame(maxWidth: .infinity)
                }
            }
        }
    }
}

private struct PetIconButton: View {
    let icon: PetIcon
    let number: Int
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            PetAvatar(icon: icon, size: FamilyLayout.petIcon)
                .padding(FamilyLayout.petIconGap)
                .overlay {
                    if isSelected {
                        Circle().strokeBorder(AppColor.accent, lineWidth: Stroke.avatarRing)
                    }
                }
                .contentShape(Circle())
        }
        .buttonStyle(PressScaleStyle())
        .sensoryFeedback(Haptic.selection.feedback, trigger: isSelected)
        .accessibilityLabel(Text(icon.rawValue.hasPrefix("cat") ? "pet_icon_cat \(number)" : "pet_icon_dog \(number)"))
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .accessibilityIdentifier("PetIcon-\(icon.rawValue)")
    }
}

#if DEBUG
    #Preview("화이트") {
        PetRegisterScreen(viewModel: .preview)
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        PetRegisterScreen(viewModel: .preview)
            .preferredColorScheme(.dark)
    }

    extension PetRegisterViewModel {
        static var preview: PetRegisterViewModel {
            PetRegisterViewModel(
                family: Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: []),
                pets: PetRepository(api: MockApiClient()),
                errorDelay: {},
                onFinished: {}
            )
        }
    }
#endif
