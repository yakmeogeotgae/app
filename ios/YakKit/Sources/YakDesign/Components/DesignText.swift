import Foundation

/// 부품 안의 고정 문구. 값은 `Resources/Localizable.xcstrings`에 있고, Android `strings.xml`과 키가 같다.
public enum DesignText {
    public static var refreshDone: String {
        string("refresh_done")
    }

    public static var doseGive: String {
        string("dose_give")
    }

    public static var doseNudge: String {
        string("dose_nudge")
    }

    public static var doseWaitRecord: String {
        string("dose_wait_record")
    }

    public static var doseMissed: String {
        string("dose_missed")
    }

    public static var badgeDone: String {
        string("badge_done")
    }

    public static var badgeSkip: String {
        string("badge_skip")
    }

    public static var badgeMiss: String {
        string("badge_miss")
    }

    public static var foldExpand: String {
        string("fold_expand")
    }

    public static var foldCollapse: String {
        string("fold_collapse")
    }

    public static var back: String {
        string("common_back")
    }

    public static var close: String {
        string("common_close")
    }

    /// `오후 9:00부터`
    public static func doseWaitFrom(_ timeText: String) -> String {
        String(format: string("dose_wait_from"), timeText)
    }

    private static func string(_ key: String) -> String {
        String(localized: String.LocalizationValue(key), bundle: .module)
    }
}
