import SwiftUI

/// 처음 한 번만 만들어 들고 있는다.
@MainActor
final class Once<Value> {
    private var value: Value?

    func callAsFunction(_ make: () -> Value) -> Value {
        if let value {
            return value
        }
        let made = make()
        value = made
        return made
    }
}

/// 다시 그려져도 뷰모델을 한 번만 만든다. 경로 화면을 감싼다.
struct OnceView<ViewModel: AnyObject, Content: View>: View {
    @State private var once = Once<ViewModel>()
    let make: @MainActor () -> ViewModel
    let content: (ViewModel) -> Content

    var body: some View {
        content(once(make))
    }
}

#Preview("화이트") {
    OnceView(make: { NSObject() }, content: { _ in Color.clear })
}

#Preview("다크") {
    OnceView(make: { NSObject() }, content: { _ in Color.clear })
        .preferredColorScheme(.dark)
}
