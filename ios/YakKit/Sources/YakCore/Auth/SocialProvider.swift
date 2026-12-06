/// 소셜 로그인 수단(MEM-1). JSON 값은 백엔드 spec 15·19의 `provider`다.
public enum SocialProvider: String, Sendable, Codable, Equatable, CaseIterable {
    case kakao = "KAKAO"
    case apple = "APPLE"
}
