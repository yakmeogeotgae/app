# Plan: iOS 설정, 내 프로필, 로그아웃, 탈퇴

- 상태: 승인
- spec: `docs/spec/34-ios-settings-profile.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | YakCore API와 목: `NextLeader`, `ApiError.nextLeaderRequired`, `ApiClient`의 `updateProfile`·`logout`·`withdraw`, `MockApiClient`(규칙 검사, 시드 회원과 구성원 바꾸기, 409 조건, 가족장 바꾸기, 혼자인 가족 삭제, 탈퇴 뒤 404) (TDD) | 목 updateProfile(정리, 400, 구성원 목록에 새 값), withdraw(다음 가족장 빠짐 409, 자신·남의 가족 409, 성공 뒤 가족장·삭제·404) |
| 2 | YakCore `LoginProviderStore`, `LastFamilyStore.clear()`, `AuthRepository`가 로그인 수단 저장 (TDD) | AC-2, AC-3(수단 저장과 없음) |
| 3 | YakCore `WithdrawalPlan`, `AccountRepository` (TDD) | AC-11(정리한 닉네임), AC-14(서버 실패해도 지움), AC-16, AC-17(가족장·혼자·구성원), AC-25(지움), AC-26(409·404 변환) |
| 4 | App `SettingsViewModel` (TDD) | AC-2, AC-3, AC-6, AC-13, AC-14, AC-16, AC-17, AC-18 |
| 5 | App `MyProfileViewModel` (TDD) | AC-7~AC-12 |
| 6 | App `NextLeaderViewModel`, `WithdrawViewModel` (TDD) | AC-19~AC-21, AC-23, AC-25, AC-26 |
| 7 | App `AppFlow`의 설정 경로, 세션 세대 값, 로그인 화면 토스트 (TDD) | AC-1, AC-15, AC-21(앞 화면 유지), AC-24, AC-25(토스트), AC-26(409에서 G5부터) |
| 8 | 화면 `SettingsScreen`, `MyProfileScreen`, `NextLeaderScreen`, `WithdrawScreen`, 로그아웃 다이얼로그, 두 톱니바퀴 연결, 문구 키, 디버그 실행 인자, `ProfileIconGrid`·`RoundCheck` 나누기 | AC-1, AC-4, AC-5, AC-22, UI 테스트: 가족 탭 → 설정 → 내 프로필 저장 → 설정, 설정 → 로그아웃 → 로그인, 설정 → 탈퇴(G5 → G6) → 로그인 |
| 9 | 스크린샷 4개 화면 × 화이트·다크·큰 글자, 시안과 맞춤 | AC-28 |
| 10 | 로그 검색, `scripts/check.sh` | AC-27 |

## 구조
```
ios/
  App/
    Flow/SettingsRoute.swift             settings, myProfile, nextLeader(WithdrawDraft), withdraw(WithdrawDraft)
    Flow/FamilyTabRoute.swift            + settings(SettingsRoute)
    Flow/FamilyRoute.swift               + settings(SettingsRoute)
    Flow/AppFlow.swift                   openSettings, showSettings, popSettings, closeWithdraw, restartWithdraw,
                                         signOut(toast:), sessionGeneration, scoped(_:)
    Flow/SettingsDestination.swift       경로 하나의 화면과 뷰모델 만들기(두 스택이 함께 쓴다)
    Flow/SessionScopedLastFamilyStore.swift  세대 값이 다르면 쓰지 않는 마지막 가족 저장소
    Flow/AppDependencies.swift           account, 세션 세대, 실행 인자(settings, myProfile, nextLeader, withdraw)
    AppRootView.swift                    로그인 화면의 토스트
    Features/Settings/SettingsScreen.swift, SettingsViewModel.swift
    Features/Settings/MyProfileScreen.swift, MyProfileViewModel.swift
    Features/Settings/NextLeaderScreen.swift, NextLeaderViewModel.swift
    Features/Settings/WithdrawScreen.swift, WithdrawViewModel.swift
    Features/Settings/WithdrawDraft.swift     계획과 지금까지 고른 다음 가족장
    Features/Start/ProfileIconGrid.swift      가입과 내 프로필이 함께 쓴다
    Features/Start/RoundCheck.swift           약관과 탈퇴 확인이 함께 쓴다
  YakKit/Sources/YakCore/
    Account/AccountRepository.swift, WithdrawalPlan.swift, LoginProviderStore.swift
    Model/NextLeader.swift
    API/ApiClient.swift, ApiError.swift, MockApiClient.swift
    Auth/AuthRepository.swift            로그인 수단 저장
    Family/LastFamilyStore.swift         clear()
```

- 연결: Screen → ViewModel → AccountRepository → ApiClient(Mock). 뷰모델은 이동을 콜백으로 `AppFlow`에 요청만 한다. 알림 설정과 약관 열기는 주입한 `openURL`로 한다.
- 탈퇴 상태: `WithdrawDraft`(계획, 고른 다음 가족장)를 경로 값에 담는다. G5에서 계속하면 고른 값을 더한 draft로 다음 경로를 쌓는다. 뒤로 가면 앞 화면의 뷰모델이 남아 고른 값이 그대로다.
- 다이얼로그: `SettingsViewModel.dialog`(로그아웃), `MyProfileViewModel.showsSaveFailure`를 화면이 `.appDialog`로 띄운다. 토스트: 탭 화면은 `MainView`의 `ToastCenter`, 가족 시작과 로그인은 각 스택에 `ToastCenter`를 둔다.
- 부품: `AppTopBar`, `AppCard`, `ListRow`, `MemberAvatar`, `AppTextField`, `AppButton`(primary, danger, ghost), `RoundCheck`, `.appDialog`, `ToastCenter`, `FullScreenError`, `BottomCTA`
