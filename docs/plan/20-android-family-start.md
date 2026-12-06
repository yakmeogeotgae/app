# Plan: Android 가족 시작, 만들기, 참여, 바꾸기

- 상태: 승인
- spec: `docs/spec/20-android-family-start.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `:core:domain` `InviteCheck`, `RemovalNotice`, `PetIcons`. `:core:data` `ApiError`의 세 경우와 `AppError` 변환, `MockData`의 가족 셋, `MockApiClient`의 6개 함수, `simulateRemoval`, `failure` (TDD) | 목 createFamily(가족장, 줄인 이름, 400), checkInvite(대소문자, 404, 만료 404, 이미 참여, 403 세지 않음, 5번째 429와 풀리는 시각, 풀린 뒤), joinFamily(성공, 404, 403, 429), registerPet(성공, 대소문자 같은 이름 409, 400), removalNotices·confirm(404), families의 가족 셋, `toString`에 이름·코드 없음(AC-38) |
| 2 | `:core:data` `LastFamilyStore`, `InMemoryLastFamilyStore`, `FamilySummary`, `FamilyRepository`, `PetRepository` (TDD) | AC-8, AC-15, AC-21~AC-25·AC-30(결과 enum), AC-31·AC-32(안내 목록과 확인, 404를 성공으로), AC-33(요약의 수, 별 뺌, 가족장), AC-36(마지막 가족, 없으면 첫 가족), AC-37(저장) |
| 3 | `:app` `DataStoreLastFamilyStore` (Robolectric 단위 테스트) | AC-37(저장·읽기, 파일이 망가지면 null) |
| 4 | `:app` `NameField`, `FamilyRequestGate`, `FamilyNameViewModel`, `PetRegisterViewModel` (TDD, 0.4초는 테스트 디스패처로) | AC-3~AC-17 (화면을 떠난 뒤에도 만들기·등록이 끝나 흐름이 이어짐 포함) |
| 5 | `:app` `JoinCodeViewModel`, `JoinConfirmViewModel` (TDD, 가상 시간 시계) | AC-18~AC-30 (잠금 카운트다운의 줄어듦과 풀림 포함) |
| 6 | `:app` `KickedViewModel`, `FamilySwitchViewModel`, `FamilyLoadViewModel`, `AppFlow`의 지금 가족과 가족 흐름, `SplashViewModel`의 안내 확인 (TDD) | AC-2, AC-23, AC-28, AC-31~AC-37 |
| 7 | `:core:designsystem` `AppTopBar`의 `actionStyle`, `CodeInput`의 `isLocked`·`focusesOnAppear` | AC-18, AC-25 (잠긴 칸은 입력을 받지 않음: Compose UI 테스트) |
| 8 | 화면 `FamilyStartScreen`, `FamilyNameScreen`, `PetRegisterScreen`, `JoinCodeScreen`, `JoinConfirmScreen`, `KickedScreen`, `FamilySwitchSheet`, `FamilyMessage`, `FamilyIconTile`, `FamilyLayout`, `FamilyHost`, `MainHost`, 오늘 화면의 가족 이름 버튼, 디버그 실행 인자(`src/debug`), 문구 키 | AC-1, AC-27, AC-2(Compose UI 테스트: 뒤로 가기), Compose UI 테스트: 가족 시작 → 만들기 → 등록 → 오늘, 가족 시작 → 코드 → 참여 → 오늘 |
| 9 | 스크린샷 7개 화면 × 화이트·다크·큰 글자, 시안과 맞춤 | AC-39 |
| 10 | 로그 검색, `scripts/check.sh` | AC-38 (`Log.` 없음) |

## 구조
```
android/
  app/src/main/java/app/yakmeogeotgae/
    AppRoot.kt                              phase로 Splash / Onboarding / Kicked / FamilyStart(FamilyHost 또는 PetSetup) / Main(MainHost)
    MainActivity.kt                         LaunchOptions로 AppFlow.start
    flow/AppFlow.kt                         + currentFamily, petSetupFamily, familyCover, showsFamilySwitch, removalNotices, pendingToast, pendingJoinRejection, navRequests(Channel)
    flow/FamilyRoute.kt                     @Serializable FamilyStart, FamilyName, JoinCode, JoinConfirm(familyId, familyName, joined, code). FamilyEntry, JoinRejection, FamilyNavRequest
    flow/FamilyRequestGate.kt               isBusy, run(block), detach(block). 범위는 FlowModule이 준다
    flow/FamilyHost.kt                      NavHost(가족 시작 또는 B7의 첫 화면), PetSetup
    flow/MainHost.kt                        지금 가족 불러오기, RootScreen, 가족 바꾸기 시트, 덮는 FamilyHost, 토스트
    di/AppModule.kt                         + Clock, LastFamilyStore(DataStore), FamilyRepository, PetRepository, MockApiClient(member, failure)
    di/FlowModule.kt                        FamilyRequestGate (@ActivityRetainedScoped)
    platform/DataStoreLastFamilyStore.kt
    feature/family/FamilyStartScreen.kt
    feature/family/FamilyNameScreen.kt, FamilyNameViewModel.kt
    feature/family/PetRegisterScreen.kt, PetRegisterViewModel.kt
    feature/family/JoinCodeScreen.kt, JoinCodeViewModel.kt
    feature/family/JoinConfirmScreen.kt, JoinConfirmViewModel.kt
    feature/family/KickedScreen.kt, KickedViewModel.kt
    feature/family/FamilySwitchSheet.kt, FamilySwitchViewModel.kt
    feature/family/FamilyLoadViewModel.kt, NameField.kt, FamilyMessage.kt, FamilyIconTile.kt, FamilyLayout.kt, SaveFailureDialog.kt
    feature/today/TodayScreen.kt            가족 이름 버튼
    RootScreen.kt                           familyName, onFamilyTap
    feature/start/SplashViewModel.kt        내보내짐 안내 확인
  app/src/debug/.../launch/LaunchOptionsReader.kt   yakMember, yakFail
  core/domain/.../model/InviteCheck.kt, RemovalNotice.kt
  core/domain/.../pet/PetIcons.kt
  core/data/.../api/ApiClient.kt, ApiError.kt, AppError.kt, MockApiClient.kt, MockData.kt
  core/data/.../family/FamilyRepository.kt, FamilySummary.kt, LastFamilyStore.kt
  core/data/.../pet/PetRepository.kt
  core/designsystem/.../component/AppTopBar.kt, CodeInput.kt
```

- 연결: Screen → ViewModel → FamilyRepository·PetRepository → ApiClient(Mock), LastFamilyStore(DataStore). 뷰모델은 `AppFlow`로 단계와 상태만 바꾸고, 경로는 `FamilyHost`가 `AppFlow`의 경로 요청을 받아 쌓는다.
- 부품: #14의 `AppButton`, `AppTextField`, `ChoiceChip`, `Segmented`, `PetAvatar`, `CodeInput`, `AppCard`, `InfoBanner`, `ListRow`, `AppSheet`, `AppDialog`, `ToastHost`, `AppTopBar`, `PageTitle`, `Mascot`, `BottomCTA`
