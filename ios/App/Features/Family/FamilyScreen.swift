import SwiftUI
import YakCore
import YakDesign

/// App-5-Family, App-5-FamilyNew, App-5-FamilyMember. 가족장만 초대 코드와 관리 줄을 본다(FAM-9).
/// 시트와 다이얼로그는 탭 바 위를 덮도록 `familyTabModals`가 띄운다.
struct FamilyScreen: View {
    let viewModel: FamilyViewModel
    /// 바꾸면 `.task(id:)`가 다시 불러온다. 앱이 앞으로 오거나 다시 시도할 때(AC-23, AC-24).
    /// 다른 화면에서 돌아오면 `.task`가 다시 돈다
    @State private var reloadKey = 0
    let onFamilyTap: () -> Void
    let onBlocked: () -> Void
    let onPetRegister: () -> Void
    let onPet: (String) -> Void
    let onStarPets: () -> Void
    let onRename: () -> Void
    let onSettings: () -> Void
    @Environment(ToastCenter.self) private var toastCenter
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    #if DEBUG
        @State private var isGalleryPresented = false
        @Environment(\.situationRunner) private var situationRunner
    #endif

    init(
        viewModel: FamilyViewModel,
        onFamilyTap: @escaping () -> Void,
        onBlocked: @escaping () -> Void,
        onPetRegister: @escaping () -> Void,
        onPet: @escaping (String) -> Void = { _ in },
        onStarPets: @escaping () -> Void = {},
        onRename: @escaping () -> Void,
        onSettings: @escaping () -> Void
    ) {
        self.viewModel = viewModel
        self.onFamilyTap = onFamilyTap
        self.onBlocked = onBlocked
        self.onPetRegister = onPetRegister
        self.onPet = onPet
        self.onStarPets = onStarPets
        self.onRename = onRename
        self.onSettings = onSettings
    }

    var body: some View {
        VStack(spacing: 0) {
            FamilyHeader(
                name: viewModel.familyName,
                onFamilyTap: onFamilyTap,
                onSettings: onSettings,
                onGallery: openGallery
            )
            switch viewModel.loadState {
            case .loading:
                SkeletonList()
                    .transition(.opacity)
            case .failed:
                FullScreenError(
                    title: String(localized: "load_failed_title"),
                    message: String(localized: "load_failed_message"),
                    retryTitle: String(localized: "common_retry"),
                    onRetry: { reloadKey += 1 }
                )
            case .loaded:
                FamilyContent(
                    viewModel: viewModel,
                    onBlocked: onBlocked,
                    onPetRegister: onPetRegister,
                    onPet: onPet,
                    onStarPets: onStarPets,
                    onRename: onRename
                )
                .transition(.opacity)
            }
        }
        .animation(
            Motion.resolve(Motion.enter(ComponentMotion.contentFade), reduceMotion: reduceMotion),
            value: viewModel.loadState
        )
        .background(AppColor.page)
        .toolbar(.hidden, for: .navigationBar)
        .task(id: reloadKey) { await viewModel.load() }
        .onDisappear { viewModel.cancel() }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            reloadKey += 1
        }
        .onChange(of: viewModel.toast, initial: true) { _, toast in
            guard toast != nil, let toast = viewModel.consumeToast() else { return }
            toastCenter.show(AppToastItem(
                icon: toast.retry ? .cloudOff : toast.isRejected ? .warn : .check,
                message: toast.message,
                action: toast.retry
                    ?
                    AppToastAction(title: String(localized: "common_retry")) { [viewModel] in
                        viewModel.retryLastAction()
                    }
                    : nil
            ))
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("FamilyScreen")
        #if DEBUG
            .fullScreenCover(isPresented: $isGalleryPresented) {
                ComponentGallery(
                    situations: DebugSituation.allCases.map(\.gallery),
                    onSituation: situationRunner.run
                ) { isGalleryPresented = false }
            }
        #endif
    }

    /// 디버그 빌드는 톱니바퀴를 길게 누르면 부품 갤러리를 연다.
    private var openGallery: (() -> Void)? {
        #if DEBUG
            { isGalleryPresented = true }
        #else
            nil
        #endif
    }
}

/// 가족 이름과 아래 화살표, 오른쪽 톱니바퀴(App-5-Family).
private struct FamilyHeader: View {
    let name: String
    let onFamilyTap: () -> Void
    let onSettings: () -> Void
    /// 디버그 빌드의 길게 누름. nil이면 없다
    let onGallery: (() -> Void)?

    var body: some View {
        HStack(spacing: Space.s8) {
            Button(action: onFamilyTap) {
                HStack(spacing: Space.s4) {
                    Text(name)
                        .appFont(AppFont.sheetTitle)
                        .foregroundStyle(AppColor.text)
                    AppIcon.chevD.image(size: Size.iconButton)
                        .foregroundStyle(AppColor.text)
                        .accessibilityHidden(true)
                }
                .frame(minHeight: Size.touch)
                .contentShape(Rectangle())
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityHint(Text("family_switch_open_hint"))
            .accessibilityIdentifier("FamilyTabName")
            Spacer(minLength: 0)
            // 누르면 설정, 디버그 빌드에서 길게 누르면 부품 갤러리다. 두 제스처가 겹치지 않게 버튼 대신 제스처로 받는다.
            AppIcon.gear.image()
                .foregroundStyle(AppColor.sub)
                .frame(width: Size.touch, height: Size.touch)
                .contentShape(Rectangle())
                .onTapGesture(perform: onSettings)
                .onLongPressGesture { onGallery?() }
                .accessibilityElement()
                .accessibilityLabel(Text("family_start_settings"))
                .accessibilityAddTraits(.isButton)
                .accessibilityAction(.default) { onSettings() }
                .accessibilityIdentifier("FamilySettings")
        }
        .padding(.leading, Space.screen)
        .padding(.trailing, Space.s8)
        .frame(minHeight: Size.topBar)
    }
}

/// 불러온 가족 탭의 내용.
private struct FamilyContent: View {
    let viewModel: FamilyViewModel
    let onBlocked: () -> Void
    let onPetRegister: () -> Void
    let onPet: (String) -> Void
    let onStarPets: () -> Void
    let onRename: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                InviteCard(viewModel: viewModel)
                    .padding(.top, Space.s8)
                    .padding(.bottom, Space.s8)
                SectionTitle(viewModel.membersTitle)
                LazyVStack(spacing: 0) {
                    ForEach(viewModel.memberItems) { item in
                        MemberRow(
                            item: item,
                            showsDivider: item.id != viewModel.memberItems.last?.id,
                            isBusy: viewModel.isRemoving,
                            onMenu: { viewModel.openMenu(item.member) }
                        )
                    }
                }
                PetSection(
                    items: viewModel.petItems,
                    showsDivider: !viewModel.isLeader,
                    onAdd: onPetRegister,
                    onPet: onPet
                )
                .padding(.top, Space.s12)
                if viewModel.isLeader {
                    SectionTitle(String(localized: "family_tab_more"))
                        .padding(.top, Space.s12)
                }
                ListRow(
                    title: String(localized: "family_tab_star"),
                    subtitle: viewModel.starredCountText,
                    showsDivider: viewModel.isLeader,
                    action: onStarPets,
                    leading: { RowIcon(icon: .star, color: AppColor.sub) }
                )
                .accessibilityIdentifier("FamilyStarRow")
                if viewModel.isLeader {
                    LeaderRows(
                        bannedCountText: viewModel.bannedCountText,
                        onBlocked: onBlocked,
                        onRename: onRename,
                        onDelete: viewModel.requestDelete
                    )
                }
            }
            .padding(.horizontal, Space.screen)
            .padding(.bottom, Space.s28)
        }
        .mascotRefreshable { await viewModel.load() }
    }
}

/// 섹션 제목 17/800 (14-components 8절).
private struct SectionTitle: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .appFont(AppFont.sectionTitle)
            .foregroundStyle(AppColor.text)
            .accessibilityAddTraits(.isHeader)
            .padding(.vertical, Space.s4)
    }
}

/// 구성원 한 줄. 이름 바로 뒤에 가족장 배지, 가족장에게는 오른쪽 `⋯`(App-5-Family).
private struct MemberRow: View {
    let item: FamilyMemberItem
    /// 마지막 구성원 아래에는 줄이 없다(App-5-Family)
    let showsDivider: Bool
    /// 내보내는 중에는 `⋯`를 끈다. 확인한 내보내기가 말없이 사라지지 않게 한다
    let isBusy: Bool
    let onMenu: () -> Void

    var body: some View {
        HStack(spacing: Space.s12) {
            MemberAvatar(icon: item.member.icon.flatMap(MemberIcon.init(rawValue:)), size: Size.petAvatarRow)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Space.s8) {
                    title
                    badge
                }
                VStack(alignment: .leading, spacing: Space.s4) {
                    title
                    badge
                }
            }
            Spacer(minLength: 0)
            if item.showsMenu {
                Button(action: onMenu) {
                    AppIcon.more.image()
                        .foregroundStyle(AppColor.hint)
                        .frame(width: Size.touch, height: Size.touch)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
                .disabled(isBusy)
                .accessibilityLabel(Text(item.menuLabel))
                .accessibilityIdentifier("MemberMenu-\(item.id)")
            }
        }
        .padding(.vertical, Space.rowVertical)
        .frame(minHeight: Size.touch)
        .overlay(alignment: .bottom) {
            if showsDivider {
                Rectangle()
                    .fill(AppColor.line)
                    .frame(height: Stroke.card)
            }
        }
        .accessibilityElement(children: .combine)
    }

    private var title: some View {
        Text(item.title)
            .appFont(AppFont.rowTitle)
            .foregroundStyle(AppColor.text)
    }

    @ViewBuilder private var badge: some View {
        if item.member.leader {
            StatusBadge(String(localized: "family_tab_leader"), kind: .accent, icon: .crown)
        }
    }
}

/// 반려동물 목록. 없으면 점선 카드(App-5-FamilyNew).
private struct PetSection: View {
    let items: [FamilyPetItem]
    /// 가족장이 아니면 목록 아래에 `별이 된 아이들`이 바로 붙는다
    let showsDivider: Bool
    let onAdd: () -> Void
    let onPet: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                SectionTitle(String(localized: "family_tab_pets_title"))
                Spacer(minLength: 0)
                if !items.isEmpty {
                    Button(action: onAdd) {
                        HStack(spacing: Space.s4) {
                            AppIcon.plus.image(size: Size.iconBadge)
                                .accessibilityHidden(true)
                            Text("family_tab_pet_add")
                                .appFont(AppFont.label)
                        }
                        .foregroundStyle(AppColor.accent)
                        // 제목 줄은 섹션 제목 높이 그대로 두고, 누를 곳만 위아래로 44pt 넘게 넓힌다(14-components 8절).
                        .touchArea(visibleHeight: Size.iconBadge)
                    }
                    .buttonStyle(PressScaleStyle())
                    .accessibilityIdentifier("FamilyPetAdd")
                }
            }
            // 넓힌 `+ 등록`의 누를 곳이 아래 반려동물 줄에 가리지 않게 위에 둔다.
            .zIndex(1)
            if items.isEmpty {
                EmptyState(
                    title: String(localized: "family_tab_pets_empty"),
                    actionTitle: String(localized: "family_tab_pets_empty_action"),
                    action: onAdd
                )
                .padding(Space.s20)
                .frame(maxWidth: .infinity)
                .overlay {
                    RoundedRectangle(cornerRadius: Radius.card)
                        .strokeBorder(AppColor.line, style: StrokeStyle(lineWidth: Stroke.outline, dash: [Space.s6]))
                }
                .padding(.top, Space.s8)
                .accessibilityIdentifier("FamilyPetEmpty")
            } else {
                LazyVStack(spacing: 0) {
                    ForEach(items) { item in
                        ListRow(
                            title: item.name,
                            subtitle: item.subtitle,
                            showsDivider: showsDivider || item.id != items.last?.id,
                            action: { onPet(item.id) },
                            leading: { PetAvatar(icon: PetIcon(rawValue: item.icon) ?? .dog1) }
                        )
                    }
                }
            }
        }
    }
}

/// 가족장만 보는 줄: 내보낸 사람, 가족 이름 바꾸기, 가족 삭제.
private struct LeaderRows: View {
    let bannedCountText: String
    let onBlocked: () -> Void
    let onRename: () -> Void
    let onDelete: () -> Void

    var body: some View {
        ListRow(
            title: String(localized: "family_tab_blocked"),
            subtitle: bannedCountText,
            action: onBlocked,
            leading: { RowIcon(icon: .lock, color: AppColor.sub) }
        )
        .accessibilityIdentifier("FamilyBlockedRow")
        ListRow(
            title: String(localized: "family_tab_rename"),
            action: onRename,
            leading: { RowIcon(icon: .edit, color: AppColor.sub) }
        )
        .accessibilityIdentifier("FamilyRenameRow")
        ListRow(
            title: String(localized: "family_tab_delete"),
            titleColor: AppColor.miss,
            subtitle: String(localized: "family_tab_delete_note"),
            showsDivider: false,
            action: onDelete,
            leading: { RowIcon(icon: .trash, color: AppColor.miss) }
        )
        .accessibilityIdentifier("FamilyDeleteRow")
    }
}

#if DEBUG
    #Preview("화이트") {
        FamilyScreen(
            viewModel: .preview,
            onFamilyTap: {},
            onBlocked: {},
            onPetRegister: {},
            onRename: {},
            onSettings: {}
        )
        .toastHost(ToastCenter())
        .preferredColorScheme(.light)
    }

    #Preview("다크") {
        FamilyScreen(
            viewModel: .preview,
            onFamilyTap: {},
            onBlocked: {},
            onPetRegister: {},
            onRename: {},
            onSettings: {}
        )
        .toastHost(ToastCenter())
        .preferredColorScheme(.dark)
    }

    extension FamilyViewModel {
        static var preview: FamilyViewModel {
            FamilyViewModel(
                familyId: MockData.ID.family,
                familyName: "콩이네",
                family: FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore()),
                clock: SystemClock(),
                waitUntil: { _ in try await Task.sleep(for: .seconds(60)) },
                copy: { _, _ in },
                share: { _ in }
            )
        }
    }
#endif
