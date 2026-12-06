import SwiftUI
import YakDesign

/// 가족 탭의 화면. 내용은 이 탭의 단계에서 더한다(docs/05-prompts.md).
struct FamilyScreen: View {
    #if DEBUG
        @State private var isGalleryPresented = false
    #endif

    var body: some View {
        // 갤러리 진입은 화면 요소 안에 둔다. 밖의 overlay로 두면 iOS 26.4에서 FamilyScreen 요소가 사라졌다(CI).
        ZStack(alignment: .topTrailing) {
            AppColor.page
                .ignoresSafeArea()
            #if DEBUG
                GalleryEntry { isGalleryPresented = true }
            #endif
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("FamilyScreen")
        #if DEBUG
            .fullScreenCover(isPresented: $isGalleryPresented) {
                ComponentGallery { isGalleryPresented = false }
            }
        #endif
    }
}

#if DEBUG
    /// 디버그 빌드에서만 있는 갤러리 진입. 오른쪽 위 44×44pt를 길게 누르면 열린다.
    /// 설정 톱니(#34)가 이 자리에 생기면 톱니를 길게 누르는 것으로 옮긴다.
    private struct GalleryEntry: View {
        let onOpen: () -> Void

        var body: some View {
            Color.clear
                .frame(width: Size.touch, height: Size.touch)
                .contentShape(Rectangle())
                .onLongPressGesture(perform: onOpen)
                .padding(.trailing, Space.s8)
                .accessibilityElement()
                .accessibilityLabel(Text(verbatim: "부품 갤러리"))
                .accessibilityAddTraits(.isButton)
                .accessibilityAction(named: Text(verbatim: "열기"), onOpen)
                .accessibilityIdentifier("GalleryEntry")
        }
    }
#endif

#Preview("화이트") {
    FamilyScreen()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    FamilyScreen()
        .preferredColorScheme(.dark)
}
