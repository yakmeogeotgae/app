import SwiftUI

/// 하단 탭 하나의 값. 부품은 이름과 아이콘만 받는다.
public struct AppTabBarItem<ID: Hashable & Sendable>: Identifiable, Sendable {
    public let id: ID
    public let title: String
    public let icon: AppIcon

    public init(id: ID, title: String, icon: AppIcon) {
        self.id = id
        self.title = title
        self.icon = icon
    }
}

/// 하단 탭 바 (14-components.md 8절). 시스템 탭 바 대신 직접 그린다.
/// 탭을 바꿀 때 애니메이션은 없다(12-motion-and-interactions.md "탭 바꾸기").
/// 화면 아래 안전 영역까지 덮는다. `bottomInset`은 화면 아래 안전 영역의 높이다(`GeometryProxy.safeAreaInsets.bottom`).
public struct AppTabBar<ID: Hashable & Sendable>: View {
    private let items: [AppTabBarItem<ID>]
    @Binding private var selection: ID
    private let bottomInset: CGFloat

    public init(items: [AppTabBarItem<ID>], selection: Binding<ID>, bottomInset: CGFloat) {
        self.items = items
        _selection = selection
        self.bottomInset = bottomInset
    }

    public var body: some View {
        HStack(alignment: .top, spacing: 0) {
            ForEach(items) { item in
                AppTabBarButton(item: item, isSelected: item.id == selection) {
                    selection = item.id
                }
            }
        }
        .padding(.top, Space.s8)
        .padding(.bottom, bottomPadding)
        .background(AppColor.tab)
        .overlay(alignment: .top) {
            Rectangle()
                .fill(AppColor.line)
                .frame(height: Stroke.card)
        }
        .ignoresSafeArea(.container, edges: .bottom)
        .accessibilityElement(children: .contain)
    }

    /// App-2-Home처럼 탭 이름이 홈 인디케이터 자리 위쪽까지 내려온다. 홈 인디케이터가 없는 기기는 아래 여백을 남긴다.
    private var bottomPadding: CGFloat {
        max(bottomInset - Space.s8, Space.s4)
    }
}

private struct AppTabBarButton<ID: Hashable & Sendable>: View {
    let item: AppTabBarItem<ID>
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: Space.s4) {
                item.icon.image(size: Size.iconTab)
                    .accessibilityHidden(true)
                Text(item.title)
                    .appFont(isSelected ? AppFont.tabOn : AppFont.tabOff)
                    .multilineTextAlignment(.center)
            }
            .foregroundStyle(isSelected ? AppColor.accent : AppColor.hint)
            // 누름 효과의 애니메이션이 켜짐 색까지 번지지 않게 한다(12-motion "탭 바꾸기": 애니메이션 없음).
            .animation(nil, value: isSelected)
            .frame(maxWidth: .infinity, minHeight: Size.touch)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityLabel(item.title)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

private struct AppTabBarPreview: View {
    @State private var selection = 0
    private let items = [
        AppTabBarItem(id: 0, title: "오늘", icon: .clock),
        AppTabBarItem(id: 1, title: "약", icon: .pill),
        AppTabBarItem(id: 2, title: "기록", icon: .cal),
        AppTabBarItem(id: 3, title: "가족", icon: .users),
    ]

    var body: some View {
        GeometryReader { proxy in
            AppColor.page
                .ignoresSafeArea()
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    AppTabBar(items: items, selection: $selection, bottomInset: proxy.safeAreaInsets.bottom)
                }
        }
    }
}

#Preview("화이트") {
    AppTabBarPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    AppTabBarPreview()
        .preferredColorScheme(.dark)
}
