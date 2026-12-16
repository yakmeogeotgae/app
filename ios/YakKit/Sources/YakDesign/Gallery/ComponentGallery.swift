#if DEBUG
    import SwiftUI

    /// 갤러리의 쪽. 이름은 실행 인자 `-gallery <이름>`과 스크린샷 이름(`Gallery-<이름>`)에 쓴다.
    public enum GalleryPage: String, CaseIterable, Identifiable, Hashable, Sendable {
        case today = "Today"
        case doseRow = "DoseRow"
        case buttons = "Buttons"
        case status = "Status"
        case inputs = "Inputs"
        case dialogs = "Dialogs"
        case toasts = "Toasts"
        case frames = "Frames"
        case images = "Images"
        /// 앱의 상황을 일으키는 디버그 메뉴. 항목은 앱이 넘긴다
        case situations = "Situations"

        public var id: String {
            rawValue
        }

        var title: String {
            switch self {
            case .today: "오늘 (App-2-Home)"
            case .doseRow: "복용 줄 상태 7개"
            case .buttons: "버튼"
            case .status: "배지, 배너, 칩, 세그먼트"
            case .inputs: "입력 (Z5, Z5b)"
            case .dialogs: "다이얼로그 (Z1)"
            case .toasts: "토스트 (Z4)"
            case .frames: "앱 바, 제목, 목록 줄, 카드, 시트"
            case .images: "그림, 빈 상태, 오류 (Z7, Z6b)"
            case .situations: "상황 일으키기"
            }
        }

        /// 실행 인자에서 `-gallery <이름>`을 읽는다. 없거나 모르는 이름이면 nil.
        public static func fromLaunchArguments(_ arguments: [String]) -> GalleryPage? {
            guard let index = arguments.firstIndex(of: "-gallery"), arguments.indices.contains(index + 1) else {
                return nil
            }
            return GalleryPage(rawValue: arguments[index + 1])
        }
    }

    /// 부품 갤러리 (05-prompts.md 1-iOS). 디버그 빌드에서만 있다.
    /// 모든 부품을 쪽마다 띄운다. 화이트·다크·큰 글자는 시뮬레이터 설정으로 바꾼다.
    /// 실행 인자 `-galleryOpen`이면 쪽이 열릴 때 띄우는 상태(다이얼로그, 시트, 토스트, 코드 오류)를 바로 띄운다.
    /// 스크린샷으로 띄운 모습을 견주려고 둔다.
    enum GalleryLaunch {
        static var opensOverlay: Bool {
            ProcessInfo.processInfo.arguments.contains("-galleryOpen")
        }
    }

    public struct GallerySituation: Identifiable, Sendable {
        public let id: String
        public let title: String

        public init(id: String, title: String) {
            self.id = id
            self.title = title
        }
    }

    public struct ComponentGallery: View {
        private let situations: [GallerySituation]
        private let onSituation: (String) -> Void
        private let onClose: () -> Void
        @State private var path: [GalleryPage]

        public init(
            initialPage: GalleryPage? = nil,
            situations: [GallerySituation] = [],
            onSituation: @escaping (String) -> Void = { _ in },
            onClose: @escaping () -> Void
        ) {
            self.situations = situations
            self.onSituation = onSituation
            self.onClose = onClose
            _path = State(initialValue: initialPage.map { [$0] } ?? [])
        }

        public var body: some View {
            NavigationStack(path: $path) {
                ScrollView {
                    VStack(spacing: 0) {
                        ForEach(GalleryPage.allCases) { page in
                            ListRow(title: page.title, subtitle: page.rawValue) {
                                path.append(page)
                            }
                        }
                    }
                    .padding(.horizontal, Space.screen)
                }
                .background(AppColor.page)
                .safeAreaInset(edge: .top, spacing: 0) {
                    AppTopBar(title: "부품 갤러리", leading: .close, onLeading: onClose)
                }
                .toolbar(.hidden, for: .navigationBar)
                .navigationDestination(for: GalleryPage.self) { page in
                    GalleryPageView(page: page, situations: situations) { id in
                        onClose()
                        onSituation(id)
                    }
                }
            }
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("ComponentGallery")
        }
    }

    private struct GalleryPageView: View {
        let page: GalleryPage
        let situations: [GallerySituation]
        let onSituation: (String) -> Void

        var body: some View {
            switch page {
            case .today: GalleryTodayPage()
            case .doseRow: GalleryDoseRowPage()
            case .buttons: GalleryButtonsPage()
            case .status: GalleryStatusPage()
            case .inputs: GalleryInputsPage()
            case .dialogs: GalleryDialogsPage()
            case .toasts: GalleryToastsPage()
            case .frames: GalleryFramesPage()
            case .images: GalleryImagesPage()
            case .situations:
                GalleryScaffold(title: page.title, background: AppColor.page) {
                    ForEach(situations) { situation in
                        ListRow(title: situation.title, subtitle: situation.id) {
                            onSituation(situation.id)
                        }
                    }
                }
            }
        }
    }

    /// 쪽의 틀: 앱 바(뒤로) + 스크롤 내용. 바탕은 시안 보드처럼 soft나 page다.
    struct GalleryScaffold<Content: View>: View {
        let title: String
        var background: Color = AppColor.soft
        @ViewBuilder let content: () -> Content
        @Environment(\.dismiss) private var dismiss

        var body: some View {
            ScrollView {
                VStack(alignment: .leading, spacing: Space.s16) {
                    content()
                }
                .padding(.horizontal, Space.screen)
                .padding(.top, Space.s8)
                .padding(.bottom, Space.s28)
            }
            // 실행 인자 `-galleryBottom`이면 쪽의 끝에서 시작한다(긴 쪽의 아래를 찍을 때).
            .defaultScrollAnchor(ProcessInfo.processInfo.arguments.contains("-galleryBottom") ? .bottom : .top)
            .background(background)
            .safeAreaInset(edge: .top, spacing: 0) {
                AppTopBar(title: title, onLeading: { dismiss() })
                    .background(background)
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    /// 갤러리에서 부품 묶음 위에 다는 작은 이름
    struct GalleryCaption: View {
        let text: String

        var body: some View {
            Text(verbatim: text)
                .appFont(AppFont.label)
                .foregroundStyle(AppColor.sub)
                .padding(.top, Space.s8)
        }
    }

    #Preview("화이트") {
        ComponentGallery {}
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        ComponentGallery {}
            .preferredColorScheme(.dark)
    }
#endif
