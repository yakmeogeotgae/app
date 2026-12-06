import SwiftUI

/// 시트·다이얼로그·토스트가 나타나는 방식 (12-motion "시트·다이얼로그·토스트", 0절 동작 줄이기).
/// 동작 줄이기가 켜지면 크기와 이동 없이 페이드만 쓴다.
enum AppEntrance: Equatable, Sendable {
    case fade
    /// 0.95→1배 + 페이드 (다이얼로그 카드)
    case scaleFade
    /// 아래에서 올라오며 페이드 (토스트)
    case slideUpFade
    /// 아래에서 올라옴 (시트, M5)
    case slideUp

    static func dialog(reduceMotion: Bool) -> AppEntrance {
        reduceMotion ? .fade : .scaleFade
    }

    static func toast(reduceMotion: Bool) -> AppEntrance {
        reduceMotion ? .fade : .slideUpFade
    }

    static func sheet(reduceMotion: Bool) -> AppEntrance {
        reduceMotion ? .fade : .slideUp
    }

    var transition: AnyTransition {
        switch self {
        case .fade: .opacity
        case .scaleFade: .scale(scale: ComponentMotion.dialogScale).combined(with: .opacity)
        case .slideUpFade: .move(edge: .bottom).combined(with: .opacity)
        case .slideUp: .move(edge: .bottom)
        }
    }
}
