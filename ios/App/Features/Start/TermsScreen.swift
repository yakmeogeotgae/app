import SwiftUI
import YakDesign

/// A1-Terms. 이용약관, 개인정보, 만 14세 이상에 모두 동의해야 계속한다(MEM-13).
struct TermsScreen: View {
    @State private var viewModel: TermsViewModel
    private let links: LegalLinks
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL

    init(viewModel: TermsViewModel, links: LegalLinks) {
        _viewModel = State(initialValue: viewModel)
        self.links = links
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: "", leading: .back, onLeading: { dismiss() })
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    PageTitle(String(localized: "terms_title"))
                        .padding(.top, Space.s16)
                        .padding(.bottom, Space.s12)
                    VStack(alignment: .leading, spacing: Space.s4) {
                        AllAgreeRow(isOn: viewModel.allAgreed) { viewModel.toggleAll() }
                        TermsRow(
                            title: String(localized: "terms_service"),
                            isOn: viewModel.isAgreed(.terms),
                            onToggle: { viewModel.toggle(.terms) },
                            onView: links.terms.map { url in { openURL(url) } } ?? {}
                        )
                        TermsRow(
                            title: String(localized: "terms_privacy"),
                            isOn: viewModel.isAgreed(.privacy),
                            onToggle: { viewModel.toggle(.privacy) },
                            onView: links.privacy.map { url in { openURL(url) } } ?? {}
                        )
                        TermsRow(
                            title: String(localized: "terms_age"),
                            isOn: viewModel.isAgreed(.age),
                            onToggle: { viewModel.toggle(.age) },
                            onView: nil
                        )
                    }
                    Text("terms_under14")
                        .appFont(AppFont.caption)
                        .foregroundStyle(AppColor.hint)
                        .padding(.top, Space.s8)
                }
                .padding(.horizontal, Space.screen)
            }
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "terms_continue")) { viewModel.continueTapped() }
                    .disabled(!viewModel.canContinue)
                    .accessibilityIdentifier("TermsContinue")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("TermsScreen")
    }
}

/// soft 면 위의 `모두 동의해요`
private struct AllAgreeRow: View {
    let isOn: Bool
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            HStack(spacing: Space.s12) {
                RoundCheck(isOn: isOn, size: StartLayout.allAgreeCheck)
                Text("terms_all")
                    .appFont(AppFont.sectionTitle)
                    .foregroundStyle(AppColor.text)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.horizontal, Space.s16)
            .padding(.vertical, Space.s16)
            .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.card, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityAddTraits(isOn ? .isSelected : [])
        .accessibilityIdentifier("TermsAll")
    }
}

/// `[필수] 이용약관 … 보기` 한 줄
private struct TermsRow: View {
    let title: String
    let isOn: Bool
    let onToggle: () -> Void
    /// nil이면 `보기`가 없다
    let onView: (() -> Void)?

    var body: some View {
        HStack(spacing: Space.s8) {
            Button(action: onToggle) {
                HStack(spacing: Space.s12) {
                    RoundCheck(isOn: isOn, size: Size.check)
                    (Text("terms_required").foregroundStyle(AppColor.accent) + Text(verbatim: " ") + Text(title))
                        .appFont(AppFont.bodyStrong)
                        .foregroundStyle(AppColor.text)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                .frame(minHeight: Size.touch)
                .contentShape(Rectangle())
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityAddTraits(isOn ? .isSelected : [])
            if let onView {
                Button(action: onView) {
                    Text("terms_view")
                        .appFont(AppFont.sub14)
                        .underline()
                        .foregroundStyle(AppColor.sub)
                        .frame(minWidth: Size.touch, minHeight: Size.touch, alignment: .trailing)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
                .accessibilityLabel(Text(title) + Text(verbatim: " ") + Text("terms_view"))
            }
        }
    }
}

/// A1의 둥근 체크. 켜짐 accent 원 + 흰 체크, 꺼짐 line 2 테두리.
private struct RoundCheck: View {
    let isOn: Bool
    let size: CGFloat

    var body: some View {
        ZStack {
            if isOn {
                Circle().fill(AppColor.accent)
                AppIcon.check.image(size: size * StartLayout.checkMarkRatio)
                    .foregroundStyle(AppColor.onAccent)
            } else {
                Circle().strokeBorder(AppColor.line, lineWidth: Stroke.checkOff)
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

#Preview("화이트") {
    TermsScreen(viewModel: TermsViewModel(onContinue: {}), links: LegalLinks(terms: nil, privacy: nil))
        .preferredColorScheme(.light)
}

#Preview("다크") {
    TermsScreen(viewModel: TermsViewModel(onContinue: {}), links: LegalLinks(terms: nil, privacy: nil))
        .preferredColorScheme(.dark)
}
