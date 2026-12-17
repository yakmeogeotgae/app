---
paths:
  - "android/**/*.kt"
  - "android/**/*.kts"
  - "android/**/*.toml"
  - "android/**/*.xml"
---

# Android 코드 규칙

`android/CLAUDE.md`의 규칙을 먼저 따른다. 이 파일은 리뷰어가 대어 보는 코드 규칙이다. 구조는 `docs/architecture.md`에 있다.

## Compose와 성능
- 화면 상태(`XxxUiState`)는 `val`만 가진 불변 `data class`로 **반드시** 만들어야 한다. 목록은 `kotlinx.collections.immutable`의 `ImmutableList`나 `@Immutable` 감싸기로 안정성을 지킨다.
- 작업하는 사람은 Composable의 매개변수에 `List`, `Map` 같은 불안정한 타입을 그대로 넘기지 않는 것을 **권장한다**. 안정되지 않은 매개변수는 부모가 다시 그려질 때 자식도 다시 그린다.
- 자주 바뀌는 값(스크롤, 진행 비율, 애니메이션 값)은 람다 수정자(`Modifier.offset { }`, `graphicsLayer { }`, `drawBehind { }`)로 **반드시** 읽어야 한다.
- 값에서 계산한 상태는 `remember(key) { }`나 `derivedStateOf`로 **반드시** 감싸야 한다. Composable 본문에서 정렬, 거르기, 날짜 계산을 하지 않는다.
- `LazyColumn`, `LazyVerticalGrid`의 항목에는 모델의 ID로 `key`를 **반드시** 줘야 한다.
- 작업하는 사람은 Composable 안에서 ViewModel 메서드를 직접 부르지 않고 `onAction` 람다만 **반드시** 넘겨야 한다.
- 오늘 날짜에 따라 값이 달라지는 화면은, 연 채로 자정이 지나면 오늘을 **반드시** 다시 읽어야 한다. 화면의 표시, 고를 수 있는 날짜, 저장할 때의 검사가 모두 새 날짜를 따른다(#22, #26).
- 모션은 `Motion`의 값만 쓰고, `rememberReduceMotion()`이 참이면 페이드로 **반드시** 바꿔야 한다.

## 상태와 코루틴
- 뷰모델은 `StateFlow<XxxUiState>` 하나를 **반드시** 내보내야 한다. 바깥에 `MutableStateFlow`를 **절대** 드러내서는 안 된다.
- 상태는 `_state.update { it.copy(...) }`로 **반드시** 바꿔야 한다. 여러 코루틴이 같은 상태를 덮어쓰지 않는다.
- 화면은 `collectAsStateWithLifecycle()`로 **반드시** 받아야 한다.
- 뷰모델의 코루틴은 `viewModelScope`에서만 **반드시** 시작해야 한다. `GlobalScope`와 `runBlocking`을 **절대** 써서는 안 된다.
- 디스패처는 Hilt로 주입받아야 한다. `Dispatchers.IO`를 코드에 직접 **절대** 적어서는 안 된다. 테스트에서 바꿔 끼운다.
- 작업하는 사람은 `catch (e: Exception)`이 `CancellationException`을 삼키지 않게 **반드시** 다시 던져야 한다.
- 현재 시각은 주입한 `Clock`(`java.time.Clock`)에서 **반드시** 읽어야 한다. `System.currentTimeMillis()`, `LocalDateTime.now()`를 앱 코드에서 직접 부르지 않는다.

## 화면 닫기
- 비동기 요청의 결과로 화면을 닫는 코드는 그 화면이 맨 위일 때만 **반드시** 닫아야 한다. 늦게 끝난 요청이 그새 연 다른 화면을 닫지 않는다(#26, #64).
- 작업하는 사람은 `popBackStack`을 부르기 전에 `currentBackStackEntry`의 경로를 **반드시** 확인해야 한다. 사용자가 누른 뒤로 가기는 `dropUnlessResumed`로 충분하다.

## 모듈
- `:core:domain`은 Android 의존성을 **절대** 가져서는 안 된다(`kotlin("jvm")` 모듈).
- `:core:designsystem`은 `:core:domain`, `:core:data`를 **절대** 가져와서는 안 된다.
- 버전은 `gradle/libs.versions.toml`에만 **반드시** 적어야 한다.

## 접근성
- 누를 수 있는 것은 최소 44dp이고 `contentDescription`이나 `semantics`의 이름이 **반드시** 있어야 한다.
- 작업하는 사람은 상태나 조건에 따라 누를 곳의 최소 높이·너비를 빼는 분기를 **절대** 써서는 안 된다. 보이는 모양만 바꾸고 누를 곳은 44dp를 지킨다(#12, #26).
- 장식 그림은 `contentDescription = null`로 **반드시** 둬야 한다.
- 글자 크기는 `AppType`의 sp만 쓰고, 화면에서 높이를 고정해 큰 글자를 자르지 않는다.

## 오류와 데이터
- 작업하는 사람은 `!!`, `lateinit`을 앱 코드에 **절대** 써서는 안 된다. Hilt의 주입 필드와 테스트는 예외다.
- Repository는 오류를 `AppError`로 **반드시** 바꿔야 한다. 화면에 예외를 그대로 넘기지 않는다.
- `다시 시도`는 실패한 요청의 동작, 대상, 값을 **반드시** 그대로 다시 보내야 한다. 실패한 뒤 화면의 선택이나 입력이 바뀌어도 같다(#29, #26).
- 모델은 `@Serializable data class`이고 필드 이름은 iOS와 **반드시** 같아야 한다.

## 보안
- 토큰은 Keystore 키로 암호화한 DataStore(`TokenStore`)에만 **반드시** 둬야 한다. `SharedPreferences`, 로그에 **절대** 남겨서는 안 된다.
- 작업하는 사람은 `Log.d`로 사용자 값을 **절대** 남겨서는 안 된다. 릴리스 빌드는 로그를 지운다.
- `AndroidManifest.xml`에서 `android:usesCleartextTraffic`을 **절대** 켜서는 안 된다. 토큰 파일은 백업 규칙(`dataExtractionRules`)에서 **반드시** 빼야 한다.
- `exported="true"`인 컴포넌트는 런처 액티비티, FCM 서비스, 카카오 SDK의 `AuthCodeHandlerActivity`(`kakao{앱 키}://oauth`, #41), `AppleRedirectActivity`(`yakmeogeotgae://apple-callback`, `state`를 확인, #42)뿐이어야 한다. 딥링크의 값은 서버 확인 전에 믿지 않는다. `scripts/lint_ui.py`의 `EXPORTED_ALLOWED`가 이 목록을 검사한다.
- 릴리스 빌드는 R8 축소를 **반드시** 켜야 한다.

## 이름과 파일
- 화면은 `feature/<기능>/<화면>Screen.kt`, 뷰모델은 `<화면>ViewModel.kt`다. 이름은 iOS와 **반드시** 같아야 한다.
- 모든 화면과 부품은 화이트·다크 `@Preview`를 **반드시** 둬야 한다.
