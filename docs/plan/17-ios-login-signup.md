# Plan: iOS 스플래시, 로그인, 약관, 가입

- 상태: 승인
- spec: `docs/spec/17-ios-login-signup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | YakCore `NicknameRules`, `ProfileIcons` (TDD) | AC-16(줄이기, 코드 포인트), AC-17(빈 값, 공백만), AC-18(30자 받음, 31자 거절), AC-19(낱자 `ㅋㅋ`, `누나!`, 이모지, 한자, 보이지 않는 문자 거절, `누나`·`Mom2`·`콩이 누나` 받음), 오류의 순서 |
| 2 | YakCore 모델과 API: `SocialProvider`, `AuthTokens`, `SignupRequest`, `LoginResult`, `SignupResult`, `ApiError.alreadySignedUp`, `MockApiClient`의 `login`, `signup` (TDD) | AC-6·AC-7(목 login 두 경우), 목 signup의 성공(새 회원, 빈 가족)·400·409 |
| 3 | YakCore `AppError`와 변환, `TokenStore`, `InMemoryTokenStore`, `AuthRepository` (TDD) | AC-1~AC-4(restore), AC-6·AC-7(login, 회원이 아니면 토큰 저장 안 함), AC-21(signup이 토큰 저장), AC-23(409 뒤 로그인), AC-24(가입 전 토큰 없음) |
| 4 | App `KeychainStore` (앱 단위 테스트) | AC-26(저장·읽기·지우기, 접근 속성) |
| 5 | App `SocialLoginClient`, `MockSocialLoginClient`, `LoginViewModel` (TDD) | AC-6~AC-10 |
| 6 | App `TermsViewModel`, `SignupProfileViewModel` (TDD, 0.4초 지연은 주입한 시계로) | AC-11~AC-13, AC-15~AC-22 |
| 7 | App `AppFlow`, `SplashViewModel`, 디버그 실행 인자, `YAK_TERMS_URL`·`YAK_PRIVACY_URL`와 Release 검사 | AC-1~AC-4(앱 단위 테스트), AC-25(UI 테스트: 뒤로 가기와 체크 유지), 검사 스크립트 테스트(임시 값이면 Release 실패) |
| 8 | 화면 `SplashScreen`, `LoginScreen`, `TermsScreen`, `SignupProfileScreen`, 빈 `FamilyStartScreen`, 문구 키 | AC-5, AC-14, UI 테스트: 처음 시작 → 가입 → 가족 시작 |
| 9 | 스크린샷 4개 화면 × 화이트·다크·큰 글자, 시안과 맞춤 | AC-27 |
| 10 | 로그 검색, `scripts/check.sh` | AC-26(토큰·닉네임 로그 없음, `print` 없음) |

## 구조
```
ios/
  App/
    YakmeogeotgaeApp.swift            AppFlow 하나를 만들어 AppRootView에 넘김
    AppRootView.swift                 flow.phase로 Splash / 시작 NavigationStack / FamilyStart / RootView(탭)
    Flow/AppFlow.swift                @Observable @MainActor. phase, onboardingPath: [OnboardingRoute], signupDraft
    Flow/OnboardingRoute.swift        terms, signupProfile
    Flow/AppDependencies.swift        ApiClient, AuthRepository, SocialLoginClient, 시계. 디버그 실행 인자 읽기
    Platform/KeychainStore.swift      TokenStore 구현 (Security)
    Platform/SocialLoginClient.swift  protocol + MockSocialLoginClient, SocialLoginError
    Features/Start/SplashScreen.swift, SplashViewModel.swift
    Features/Start/LoginScreen.swift, LoginViewModel.swift
    Features/Start/TermsScreen.swift, TermsViewModel.swift
    Features/Start/SignupProfileScreen.swift, SignupProfileViewModel.swift
    Features/Family/FamilyStartScreen.swift   빈 화면 (#18이 채움)
  YakKit/Sources/YakCore/
    Member/NicknameRules.swift, ProfileIcons.swift
    Auth/SocialProvider.swift, AuthTokens.swift, SignupRequest.swift, LoginResult.swift
    Auth/TokenStore.swift            protocol + InMemoryTokenStore
    Auth/AuthRepository.swift        restore, login, signup → LaunchDestination
    API/AppError.swift
  Config/Base.xcconfig               YAK_TERMS_URL, YAK_PRIVACY_URL = PLACEHOLDER_
  Scripts/check-release-team.sh      약관 주소의 임시 값도 검사
```

- 연결: Screen → ViewModel → AuthRepository → ApiClient(Mock), TokenStore(Keychain). 뷰모델은 이동을 `AppFlow`에 요청만 한다.
- `SignupDraft`(provider, providerToken, 동의 3개)는 `AppFlow`가 메모리에만 들고, 가입이 끝나거나 로그인 화면으로 돌아가면 지운다.
- 부품: #12의 `AppButton`(kakao, apple, primary), `AppCheck`, `AppTextField`, `AppTopBar`, `PageTitle`, `MemberAvatar`, `Mascot`, `AppDialog`, `BottomCTA`
