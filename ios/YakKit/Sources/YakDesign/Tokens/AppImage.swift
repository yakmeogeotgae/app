// 약먹었개 그림 이름 (dev-kit/ios/Assets.xcassets 와 같아요)
// 아이콘은 template 이라 .foregroundStyle()로 색을 입혀요. 마스코트·아바타·발도장은 원래 색 그대로예요.
// Android 쪽 R.drawable 이름과 똑같이 맞췄어요.

import SwiftUI

public enum AppIcon: String, CaseIterable, Sendable {
    case apple = "ic_apple"
    case bell = "ic_bell"
    case cal = "ic_cal"
    case check = "ic_check"
    case chevD = "ic_chev_d"
    case chevL = "ic_chev_l"
    case chevR = "ic_chev_r"
    case clock = "ic_clock"
    case cloudOff = "ic_cloud_off"
    case copy = "ic_copy"
    case crown = "ic_crown"
    case door = "ic_door"
    case edit = "ic_edit"
    case eye = "ic_eye"
    case gear = "ic_gear"
    case heart = "ic_heart"
    case hourglass = "ic_hourglass"
    case info = "ic_info"
    case kakao = "ic_kakao"
    case lock = "ic_lock"
    case logout = "ic_logout"
    case more = "ic_more"
    case phone = "ic_phone"
    case pill = "ic_pill"
    case plus = "ic_plus"
    case refresh = "ic_refresh"
    case search = "ic_search"
    case send = "ic_send"
    case skip = "ic_skip"
    case sparkle = "ic_sparkle"
    case star = "ic_star"
    case trash = "ic_trash"
    case undo = "ic_undo"
    case users = "ic_users"
    case warn = "ic_warn"
    case x = "ic_x"

    /// 아이콘 (기본 24, stroke 2). 색은 바깥에서 foregroundStyle로.
    public func image(size: CGFloat = Size.icon) -> some View {
        Image(rawValue)
            .renderingMode(self == .kakao ? .original : .template)
            .resizable()
            .scaledToFit()
            .frame(width: size, height: size)
    }
}

public enum MascotMood: String, CaseIterable, Sendable {
    case happy   // 기본
    case cheer   // 먹였어요 직후, 마지막 약 완료 효과
    case sleep   // 다 챙김, 기록 없는 날
    case sad     // 놓침, 오류, 내보내짐
    case worry   // 알림 꺼짐
}

/// 마스코트. 코랄 면 위에서는 sticker: true (흰 테두리)
public struct Mascot: View {
    public let mood: MascotMood
    public var size: CGFloat = Size.mascotEmpty
    public var sticker: Bool = false
    public init(_ mood: MascotMood, size: CGFloat = Size.mascotEmpty, sticker: Bool = false) {
        self.mood = mood; self.size = size; self.sticker = sticker
    }
    public var body: some View {
        Image("mascot_\(mood.rawValue)\(sticker ? "_sticker" : "")")
            .resizable()
            .scaledToFit()
            .frame(width: size, height: size)
            .accessibilityHidden(true)
    }
}

public enum PetIcon: String, CaseIterable, Codable, Sendable {
    case dog1, dog2, dog3, dog4, cat1, cat2, cat3, cat4
    public var assetName: String { "pet_\(rawValue)" }
}

public enum MemberIcon: String, CaseIterable, Codable, Sendable {
    case sun, flower, leaf, cloud, star, moon, heart, drop
    public var assetName: String { "member_\(rawValue)" }
}

public enum EffectImage {
    /// 발도장: 먹였어요 완료 효과(M3b)에만 써요
    public static let paw = "effect_paw"
}
