# Plan: Android 스플래시, 로그인, 약관, 가입

- 상태: 승인
- spec: `docs/spec/19-android-login-signup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `:core:domain` `NicknameRules`, `ProfileIcons` (TDD) | AC-16(줄이기, 코드 포인트), AC-17(빈 값, 공백만), AC-18(30자 받음, 31자 거절), AC-19(낱자 `ㅋㅋ`, `누나!`, 이모지, 한자, 보이지 않는 문자 거절, `누나`·`Mom2`·`콩이 누나` 받음), 오류의 순서 |
| 2 | `:core:domain` `SocialProvider`, `AuthTokens`, `SignupRequest`. `:core:data` `LoginResult`, `SignupResult`, `ApiError.AlreadySignedUp`, `MockApiClient`의 `login`, `signup` (TDD) | AC-6·AC-7(목 login 두 경우), 목 signup의 성공(새 회원, 빈 가족)·400·409, 토큰과 요청의 `toString`에 원문이 없음(AC-26) |
| 3 | `:core:data` `AppError`와 변환, `TokenStore`, `InMemoryTokenStore`, `AuthRepository` (TDD) | AC-1~AC-4(restore), AC-6·AC-7(login, 회원이 아니면 토큰 저장 안 함), AC-21(signup이 토큰 저장), AC-23(409 뒤 로그인), AC-24(가입 전 토큰 없음), `IOException` → Offline |
| 4 | `:app` `KeystoreTokenStore`, `TokenCipher` (Robolectric 단위 테스트, 소프트웨어 키), 백업 규칙 | AC-26(저장·읽기·지우기, 파일에 원문 없음, 복호화 실패면 지우고 null) |
| 5 | `:app` `SocialLoginClient`, `MockSocialLoginClient`, `AppFlow`, `LoginViewModel` (TDD) | AC-6~AC-10, AppFlow의 초안 지우기 |
| 6 | `:app` `TermsViewModel`, `SignupProfileViewModel` (TDD, 0.4초는 테스트 디스패처로) | AC-11~AC-13, AC-15~AC-22 |
| 7 | `:app` `SplashViewModel`, Hilt 모듈, 디버그 실행 인자(`src/debug`, `src/release`), `LegalLinks`, `verifyReleaseConfig` | AC-1~AC-4(뷰모델 테스트), `LegalLinks`의 임시 값·http 거절 테스트, `LaunchOptions` 인자 읽기 테스트, `verifyReleaseConfig`가 임시 값에 실패하고 실제 값에 통과함(명령 실행으로 확인) |
| 8 | `:core:designsystem` `AppTextField`의 `count` 주입, 글자 수 색은 최대를 넘을 때만 (TDD) | AC-16, AC-18 |
| 9 | 화면 `SplashScreen`, `LoginScreen`, `TermsScreen`, `SignupProfileScreen`, 빈 `FamilyStartScreen`, `IntroBackground`, `StartLayout`, `AppRoot`(단계와 경로), 문구 키 | AC-5, AC-14, AC-25(Compose UI 테스트: 뒤로 가기와 체크 유지), Compose UI 테스트: 처음 시작 → 약관 → 가입 → 가족 시작 |
| 10 | 스크린샷 4개 화면 × 화이트·다크·큰 글자, 시안과 맞춤 | AC-27 |
| 11 | 로그 검색, `scripts/check.sh` | AC-26(`Log.` 없음, 토큰·닉네임 로그 없음) |

## 구조
```
android/
  gradle.properties                        yak.termsUrl, yak.privacyUrl, yak.apiBaseUrl = PLACEHOLDER_
  gradle/libs.versions.toml                navigation-compose, hilt-navigation-compose, lifecycle-viewmodel-compose, datastore-preferences, kotlinx-coroutines-test(app)
  app/build.gradle.kts                     BuildConfig 주소, verifyReleaseConfig, kotlin-serialization 플러그인
  app/src/main/java/app/yakmeogeotgae/
    MainActivity.kt                        LaunchOptions를 읽어 AppFlow.start, AppRoot를 그림
    AppRoot.kt                             phase로 Splash / OnboardingHost / FamilyStart / RootScreen
    flow/AppFlow.kt                        @ActivityRetainedScoped. phase: StateFlow<AppPhase>, signupDraft
    flow/OnboardingRoute.kt                @Serializable Login, Terms, SignupProfile
    flow/OnboardingHost.kt                 NavHost. 로그인으로 돌아오면 초안 지움
    di/AppModule.kt                        ApiClient(Mock), TokenStore(Keystore), SocialLoginClient(Mock), 디스패처, LegalLinks
    platform/KeystoreTokenStore.kt         TokenStore 구현 (DataStore + TokenCipher)
    platform/TokenCipher.kt                interface + KeystoreTokenCipher (AES-256-GCM)
    platform/SocialLoginClient.kt          interface + MockSocialLoginClient, SocialLoginError
    platform/LegalLinks.kt
    feature/start/SplashScreen.kt, SplashViewModel.kt
    feature/start/LoginScreen.kt, LoginViewModel.kt
    feature/start/TermsScreen.kt, TermsViewModel.kt
    feature/start/SignupProfileScreen.kt, SignupProfileViewModel.kt
    feature/start/IntroBackground.kt, StartLayout.kt
    feature/family/FamilyStartScreen.kt    빈 화면 (#18의 Android 짝이 채움)
  app/src/debug/.../launch/LaunchOptions.kt   인텐트 추가 값 읽기
  app/src/release/.../launch/LaunchOptions.kt 기본값만
  core/domain/.../member/NicknameRules.kt, ProfileIcons.kt
  core/domain/.../auth/SocialProvider.kt, AuthTokens.kt, SignupRequest.kt
  core/data/.../auth/LoginResult.kt, TokenStore.kt, AuthRepository.kt
  core/data/.../api/AppError.kt
```

- 연결: Screen → ViewModel → AuthRepository → ApiClient(Mock), TokenStore(Keystore). 뷰모델은 `AppFlow`로 단계와 초안만 바꾸고, 경로는 화면이 받은 람다가 쌓는다.
- 부품: #14의 `AppButton`(Kakao, Apple, Primary), `AppTextField`, `AppTopBar`, `PageTitle`, `MemberAvatar`, `Mascot`, `AppDialog`, `BottomCTA`
