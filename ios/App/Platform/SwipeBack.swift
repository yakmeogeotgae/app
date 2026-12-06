import UIKit

/// 시스템 내비게이션 바를 숨겨도 뒤로 밀기 제스처를 살린다(14-components.md 12절 AppTopBar 메모).
extension UINavigationController: @retroactive UIGestureRecognizerDelegate {
    override open func viewDidLoad() {
        super.viewDidLoad()
        interactivePopGestureRecognizer?.delegate = self
    }

    public func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        guard gestureRecognizer === interactivePopGestureRecognizer else { return true }
        // 화면 전환 중에 밀면 스택이 멈출 수 있어 막는다.
        return viewControllers.count > 1 && transitionCoordinator == nil
    }
}
