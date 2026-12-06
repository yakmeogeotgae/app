// 약먹었개 햅틱 5종 (12-motion-and-interactions.md 0절)
// 이 다섯 가지만 써요. 같은 순간에 두 번 울리지 않아요. 동작 줄이기와 상관없이 울려요.
// SwiftUI에서는 .sensoryFeedback(Haptic.success.feedback, trigger:)로도 쓸 수 있어요.

import SwiftUI
#if canImport(UIKit) && !os(watchOS)
import UIKit
#endif

public enum Haptic {
    case success    // 먹였어요, 다 챙김
    case warning    // 동시 기록 충돌 (409)
    case error      // 초대 코드 틀림, 잠김
    case light      // 잔소리 보냄, 건너뛰기 확정, 당김 새로고침 임계점
    case selection  // 스와이프 임계점, 피커·칩 바꾸기, 시트 닫힘 임계점

    @MainActor
    public func play() {
        #if canImport(UIKit) && !os(watchOS)
        switch self {
        case .success:   UINotificationFeedbackGenerator().notificationOccurred(.success)
        case .warning:   UINotificationFeedbackGenerator().notificationOccurred(.warning)
        case .error:     UINotificationFeedbackGenerator().notificationOccurred(.error)
        case .light:     UIImpactFeedbackGenerator(style: .light).impactOccurred()
        case .selection: UISelectionFeedbackGenerator().selectionChanged()
        }
        #endif
    }

    /// SwiftUI .sensoryFeedback 용
    public var feedback: SensoryFeedback {
        switch self {
        case .success:   return .success
        case .warning:   return .warning
        case .error:     return .error
        case .light:     return .impact(weight: .light)
        case .selection: return .selection
        }
    }
}
