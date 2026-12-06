# 약먹었개 Android (Kotlin + Jetpack Compose)

맨 위 CLAUDE.md의 공통 규칙을 먼저 따른다.

## 환경
- minSdk 26, target·compile은 최신. Kotlin 2.x, Compose BOM, Material 3는 바탕(colorScheme)으로만 쓴다.
- 라이브러리: Hilt, Navigation Compose(타입 있는 경로), Retrofit + OkHttp + kotlinx.serialization, DataStore, Kakao SDK v2, Firebase Messaging. 이 밖의 것은 먼저 묻는다.
- 버전은 `gradle/libs.versions.toml` 한곳에서 관리한다.
- 확인 명령:
  - 만들기·테스트: `./gradlew testDebugUnitTest assembleDebug`
  - 설치: `./gradlew installDebug`
  - 스크린샷: `adb exec-out screencap -p > /tmp/shot.png`
  - 다크 모드: `adb shell cmd uimode night yes`
  - 큰 글자: `adb shell settings put system font_scale 1.3`

## 구조
- `app/`: MainActivity, 내비게이션, `feature/<기능>/<화면>Screen.kt` + `<화면>ViewModel.kt`
- `core/designsystem/`: 토큰(dev-kit에서 복사), `res/drawable`, `res/font`, 공용 부품(`component/`), 부품 갤러리
- `core/domain/`: 순수 Kotlin 모듈. 모델, TimeRules, Josa. Android 의존성을 넣지 않는다.
- `core/data/`: ApiClient(인터페이스·Retrofit·Mock), Repository

## 규칙
- 맨 바깥을 `YakTheme { }`로 감싼다. 색은 `YakTheme.colors.*`, 글자는 `AppType.*`, 간격은 `Space.*`, 모양은 `AppShapes.*`만 쓴다.
- 화면은 `XxxScreen(viewModel)` → 상태만 받는 `XxxContent(state, onAction)`으로 나눠 `@Preview`를 화이트·다크 둘 다 둔다.
- 누를 수 있는 것에는 `Modifier.pressScale(interactionSource)`를 붙이고, 물결(ripple)은 끈다(`indication = null`). 누를 곳은 최소 44dp.
- 햅틱은 `rememberHaptic()`으로 Haptic 5종만 쓴다.
- Material `TextField`, `FilterChip`, `AlertDialog`, `TimePicker`, 기본 `NavigationBar` 모양을 그대로 쓰지 않는다. 14-components.md대로 직접 그린다.
- edge-to-edge로 그리고, 상태 바 아이콘 색을 화면 배경에 맞춘다(오늘 화면 화이트 모드는 코랄 위라 밝은 아이콘).
- 글자 크기(sp)를 고정하지 않는다. 글자가 커지면 줄을 바꾸고, DoseRow 오른쪽 버튼은 줄 아래로 내려간다.
- Android 13 이상은 알림 권한(POST_NOTIFICATIONS)을 Z6c 시트로 이유를 보여 준 뒤에 묻는다.
