# Plan: iOS 가족 시작, 만들기, 참여, 바꾸기

- 상태: 승인
- spec: `docs/spec/18-ios-family-start.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | YakCore 모델과 API: `InviteCheck`, `RemovalNotice`, `FamilySummary`, `PetIcons`, `ApiError`의 세 경우, `MockApiClient`의 가족 둘 시드와 6개 함수, `simulateRemoval` (TDD) | 목 createFamily(가족장, 줄인 이름, 400), checkInvite(대소문자, 404, 이미 참여, 403 세지 않음, 5번째 429와 풀리는 시각, 풀린 뒤), joinFamily(성공, 404, 403, 429), registerPet(성공, 대소문자 같은 이름 409, 400), removalNotices·confirm, families의 가족 셋 |
| 2 | YakCore `LastFamilyStore`, `UserDefaultsLastFamilyStore`, `FamilyRepository`, `PetRepository` (TDD) | AC-8, AC-15, AC-21~AC-25·AC-30(결과 enum), AC-31·AC-32(안내 목록과 확인), AC-33(요약의 수, 별 뺌, 가족장), AC-36(마지막 가족, 없으면 첫 가족), AC-37(저장) |
| 3 | App `FamilyNameViewModel`, `PetRegisterViewModel` (TDD, 0.4초 지연 주입) | AC-3~AC-17 |
| 4 | App `JoinCodeViewModel`, `JoinConfirmViewModel` (TDD, 시계 주입) | AC-18~AC-30 (잠금 카운트다운의 줄어듦과 풀림 포함) |
| 5 | App `KickedViewModel`, `FamilySwitchViewModel`, `AppFlow`의 지금 가족과 가족 흐름, 스플래시의 안내 확인 (TDD) | AC-2, AC-23, AC-28, AC-31~AC-37 |
| 6 | 화면 `FamilyStartScreen`, `FamilyNameScreen`, `PetRegisterScreen`, `JoinCodeScreen`, `JoinConfirmScreen`, `KickedScreen`, `FamilySwitchSheet`, 오늘 화면의 가족 이름 버튼, 디버그 실행 인자, 문구 키 | AC-1, AC-27, UI 테스트: 가족 시작 → 만들기 → 등록 → 오늘, 가족 시작 → 코드 → 참여 → 오늘 |
| 7 | 스크린샷 7개 화면 × 화이트·다크·큰 글자, 시안과 맞춤 | AC-39 |
| 8 | 로그 검색, `scripts/check.sh` | AC-38 |

## 구조
```
ios/
  App/
    Flow/AppFlow.swift                 currentFamily, familyPath: [FamilyRoute], petSetupFamily, 덮어 여는 흐름, kicked 안내 목록
    Flow/FamilyRoute.swift             familyName, joinCode, joinConfirm(InviteCheck, code). 반려동물 등록은 경로 밖(petSetupFamily)이다
    Flow/AppDependencies.swift         FamilyRepository, PetRepository, LastFamilyStore, 시계, 실행 인자
    Features/Family/FamilyStartScreen.swift
    Features/Family/FamilyNameScreen.swift, FamilyNameViewModel.swift
    Features/Family/PetRegisterScreen.swift, PetRegisterViewModel.swift
    Features/Family/JoinCodeScreen.swift, JoinCodeViewModel.swift
    Features/Family/JoinConfirmScreen.swift, JoinConfirmViewModel.swift
    Features/Family/KickedScreen.swift, KickedViewModel.swift
    Features/Family/FamilySwitchSheet.swift, FamilySwitchViewModel.swift
    Flow/FamilyFlowViews.swift              가족 시작과 B7이 함께 쓰는 NavigationStack, 탭 화면과 시트(MainView)
  YakKit/Sources/YakCore/
    Family/FamilyRepository.swift, LastFamilyStore.swift, FamilySummary.swift, InviteCheck.swift
    Pet/PetRepository.swift, PetIcons.swift
    API/ApiClient.swift, ApiError.swift, MockApiClient.swift, MockData.swift
```

- 연결: Screen → ViewModel → FamilyRepository·PetRepository → ApiClient(Mock), LastFamilyStore(App Group). 뷰모델은 이동을 `AppFlow`에 요청만 한다.
- 부품: #12의 `AppButton`, `AppTextField`, `ChoiceChip`, `Segmented`, `PetAvatar`, `CodeInput`, `AppCard`, `InfoBanner`, `ListRow`, `.appSheet`, `.appDialog`, `ToastCenter`, `AppTopBar`, `PageTitle`, `Mascot`, `BottomCTA`
