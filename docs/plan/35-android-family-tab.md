# Plan: Android 가족 탭, 초대 코드, 구성원, 내보낸 사람

- 상태: 승인
- spec: `docs/spec/35-android-family-tab.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `:core:domain` `FamilyMember`, `BannedMember`. `:core:data` `ApiClient` 함수 여섯, `MockApiClient`(권한 403·404·409, 만료 null, 새 코드, 차단 날짜, 처방 가족별), 시드(아이콘, 민수, 참여 시각, 차단), `simulateFreshFamily`, `simulateInvite` (TDD) | 목 members(가족장 표시, 참여 시각), invite(만료 null, 구성원 403), createInvite(형식, 24시간, 이전 코드 확인 404), removeMember(성공 뒤 차단·안내, 자신 409, 남 403, 없는 사람 404), bans·unban(목록, 날짜, 404), `toString`에 닉네임 없음(AC-25) |
| 2 | `:core:domain` `InviteCountdown` (TDD) | AC-3(시·분, 올림, 1시간 경계의 직전·정확히·직후, 다음 바뀌는 시각), AC-4(만료) |
| 3 | `:core:data` `FamilyOverview`, `FamilyRepository`의 가족 탭 함수 (TDD) | AC-10(가족장 아님: 코드·차단 요청 안 함), AC-11(가족장 먼저, 나), AC-17(별 뺌, 약 수), AC-20(별 수, 내보낸 수), 오류 변환 |
| 4 | `:app` `FamilyViewModel` (TDD, `SchedulerClock`, 가짜 `InviteSender`) | AC-2~AC-10, AC-12~AC-16, AC-18, AC-20, AC-23, AC-24(다시 불러오기, 내보낸 사람의 403 토스트) |
| 5 | `:app` `BlockedViewModel` (TDD) | AC-21, AC-22, AC-23 |
| 6 | `:core:designsystem` `ListRow`의 `titleColor`, `AppButton`의 꽉 찬 작은 버튼 좌우 8 | App-5-Family의 가족 삭제 줄, 카카오 버튼 |
| 7 | 화면 `FamilyScreen`, `InviteCard`, `MemberMenuSheet`, `BlockedScreen`, 다이얼로그 셋, `FamilyTabHost`, `FamilyTabRoute`, `AppFlow`의 가족 탭 요청, `PetRegisterScreen`의 뒤로 가기, `RootScreen`의 가족 탭 칸, `InviteSender`, 문구 키, 디버그 실행 인자 | AC-1, AC-11, AC-13, AC-19, AC-21(Compose UI 테스트: 가족 탭 → 내보낸 사람 → 차단 풀기, 가족 탭 → 등록 → 가족 탭, 시스템 뒤로 가기) |
| 8 | 스크린샷 6개 화면 × 화이트·다크·큰 글자, 시안과 맞춤 | AC-26 |
| 9 | 로그 검색, `scripts/check.sh` | AC-25 (`Log.` 없음) |

## 구조
```
android/
  app/src/main/java/app/yakmeogeotgae/
    flow/AppFlow.kt                         + familyTabNavRequests(Channel), petRegisteredFromFamilyTab, blockedForbidden, consumeFamilyTabForbidden, 디버그 가족 탭 시작
    flow/FamilyTabRoute.kt                  @Serializable Tabs, Blocked, PetRegister. FamilyTabNavRequest
    flow/FamilyTabHost.kt                   NavHost(탭 화면, 내보낸 사람, 반려동물 등록). 지금 가족마다 새로 만든다
    flow/MainHost.kt                        RootScreen 대신 FamilyTabHost
    RootScreen.kt                           initialTab, familyTab 칸
    platform/InviteSender.kt                InviteSender, SystemInviteSender
    di/AppModule.kt                         + InviteSender
    feature/family/FamilyScreen.kt, FamilyViewModel.kt
    feature/family/InviteCard.kt
    feature/family/MemberMenuSheet.kt
    feature/family/FamilyTabDialogs.kt      내보내기, 새 코드, 차단 풀기의 AppDialogContent
    feature/family/BlockedScreen.kt, BlockedViewModel.kt
    feature/family/PetRegisterScreen.kt, PetRegisterViewModel.kt   origin
    feature/family/FamilyLayout.kt          menuAvatar
  app/src/debug/.../launch/LaunchOptionsReader.kt   yakDialog
  core/domain/.../model/FamilyMember.kt, BannedMember.kt
  core/domain/.../family/InviteCountdown.kt
  core/data/.../api/ApiClient.kt, MockApiClient.kt, MockData.kt
  core/data/.../family/FamilyOverview.kt, FamilyRepository.kt
  core/designsystem/.../component/ListRow.kt, AppButton.kt
```

- 연결: Screen → ViewModel → FamilyRepository → ApiClient(Mock). 뷰모델은 이동을 `AppFlow`에, 클립보드와 공유는 `InviteSender`에 요청만 한다.
- 부품: #14의 `AppButton`(primary, outline, kakao, ghost, danger, secondary), `ListRow`, `MemberAvatar`, `PetAvatar`, `StatusBadge`(accent, crown), `InfoBanner`, `EmptyState`, `FullScreenError`, `AppTopBar`, `AppSheet`, `AppDialog`, `ToastHost`
