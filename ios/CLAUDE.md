# 약먹었개 iOS (Swift + SwiftUI)

맨 위 CLAUDE.md의 공통 규칙을 먼저 따른다.

## 환경
- iOS 17 이상, Swift 6, SwiftUI. 외부 라이브러리는 Kakao SDK, Firebase Messaging만 쓴다.
- 프로젝트 파일은 XcodeGen이다. `project.yml`만 고치고 `xcodegen generate`로 만든다. `.xcodeproj`는 직접 고치지 않는다.
- 확인 명령:
  - 만들기·테스트: `xcodegen generate && xcodebuild -scheme Yakmeogeotgae -destination 'platform=iOS Simulator,name=iPhone 17' test` (시뮬레이터 이름은 `xcrun simctl list devices`로 확인)
  - 스크린샷: `xcrun simctl io booted screenshot /tmp/shot.png`
  - 다크 모드: `xcrun simctl ui booted appearance dark`
  - 큰 글자: `xcrun simctl ui booted content_size extra-extra-large`

## 구조
- `App/`: 앱 진입점, 화면 이동, `Features/<기능>/<화면>Screen.swift` + `<화면>ViewModel.swift`
- `YakKit/Sources/YakDesign/`: 토큰(`Tokens/`, dev-kit에서 복사), 공용 부품(`Components/`), 부품 갤러리
- `YakKit/Sources/YakCore/`: 모델, ApiClient(프로토콜·Live·Mock), TimeRules, Josa. SwiftUI를 import하지 않는다.

## 규칙
- 색은 `AppColor.*`, 글자는 `.appFont(AppFont.*)`, 간격은 `Space.*`, 모서리는 `Radius.*`만 쓴다.
- 뷰모델은 `@Observable` + `@MainActor`. 화면에서 네트워크를 직접 부르지 않는다.
- 버튼과 누를 수 있는 줄에는 `PressScaleStyle()`을 붙인다. 누를 곳은 최소 44×44.
- 햅틱은 `Haptic.*.play()` 또는 `.sensoryFeedback(Haptic.*.feedback, trigger:)`만 쓴다.
- 시스템 `alert`, 기본 내비게이션 바, 기본 탭 바 모양은 쓰지 않는다(AppDialog, AppTopBar, AppTabBar). 뒤로 밀기 제스처는 살린다.
- Dynamic Type을 막지 않는다. 글자가 커지면 줄을 바꾸고, DoseRow 오른쪽 버튼은 줄 아래로 내려간다.
- 모든 화면과 부품에 `#Preview`를 화이트·다크 둘 다 둔다.
- 토큰은 Keychain 접근 그룹에, 설정은 App Group `UserDefaults`에 둔다(나중 위젯·워치용).
