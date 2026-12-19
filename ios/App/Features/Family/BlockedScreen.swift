import SwiftUI
import YakCore
import YakDesign

/// G8-Blocked. 가족장이 내보낸 사람의 차단을 푼다(FAM-15, FAM-20).
struct BlockedScreen: View {
    let viewModel: BlockedViewModel
    /// 바꾸면 `.task(id:)`가 다시 불러온다(다시 시도)
    @State private var reloadKey = 0
    let onBack: () -> Void
    @Environment(ToastCenter.self) private var toastCenter

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: String(localized: "blocked_title"), onLeading: onBack)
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
                ScrollView {
                    VStack(alignment: .leading, spacing: Space.s8) {
                        Text("blocked_message")
                            .appFont(AppFont.waitNote)
                            .foregroundStyle(AppColor.hint)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(.top, Space.s12)
                        LazyVStack(spacing: 0) {
                            ForEach(viewModel.items) { item in
                                BlockedRow(item: item, isBusy: viewModel.isUnbanning) {
                                    viewModel.requestUnban(item.member)
                                }
                            }
                        }
                    }
                    .padding(.horizontal, Space.screen)
                }
            }
        }
        .background(AppColor.page)
        .toolbar(.hidden, for: .navigationBar)
        .task(id: reloadKey) { await viewModel.load() }
        .onDisappear { viewModel.cancel() }
        .onChange(of: viewModel.toast) { _, toast in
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
        .accessibilityIdentifier("BlockedScreen")
    }
}

/// 내보낸 사람 한 줄: 아이콘, 닉네임, 내보낸 날, `차단 풀기`.
private struct BlockedRow: View {
    let item: BlockedItem
    let isBusy: Bool
    let onUnban: () -> Void

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: Space.s12) {
                profile
                Spacer(minLength: 0)
                button
            }
            VStack(alignment: .leading, spacing: Space.s8) {
                profile
                button
            }
        }
        .padding(.vertical, Space.rowVertical)
    }

    private var profile: some View {
        HStack(spacing: Space.s12) {
            MemberAvatar(icon: item.member.icon.flatMap(MemberIcon.init(rawValue:)), size: Size.petAvatarRow)
            VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                Text(item.name)
                    .appFont(AppFont.rowTitle)
                    .foregroundStyle(AppColor.text)
                if let subtitle = item.subtitle {
                    Text(subtitle)
                        .appFont(AppFont.sub14)
                        .foregroundStyle(AppColor.sub)
                }
            }
        }
        .accessibilityElement(children: .combine)
    }

    private var button: some View {
        AppButton(String(localized: "blocked_unban"), kind: .secondary, size: .small, width: .hug, action: onUnban)
            .disabled(isBusy)
            .accessibilityIdentifier("BlockedUnban-\(item.id)")
    }
}

#if DEBUG
    #Preview("화이트") {
        BlockedScreen(viewModel: .preview, onBack: {})
            .toastHost(ToastCenter())
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        BlockedScreen(viewModel: .preview, onBack: {})
            .toastHost(ToastCenter())
            .preferredColorScheme(.dark)
    }

    extension BlockedViewModel {
        static var preview: BlockedViewModel {
            BlockedViewModel(
                familyId: MockData.ID.family,
                family: FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore())
            )
        }
    }
#endif
