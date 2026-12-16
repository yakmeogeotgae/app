# Spec: Android 설정, 내 프로필, 로그아웃, 탈퇴

- 상태: 승인
- 티켓: #36
- 관련: iOS 짝 `docs/spec/34-ios-settings-profile.md`, `docs/05-prompts.md` 8-Android, `policy/member.md` MEM-5·7·8·10·11·14·15·17, `policy/family.md` FAM-19·22, `design/10-exceptions-and-copy.md` 0절·1절·7절, 화면 G1-Settings·G4-MyProfile·G5-NextLeader·G6-Withdraw, Android 앞 티켓 `docs/spec/20-android-family-start.md`·`35-android-family-tab.md`, `docs/architecture.md`

## 목표
Android 회원이 설정에서 내 프로필을 바꾸고, 휴대폰의 알림 설정을 열고, 로그아웃하거나 탈퇴한다. iOS(#34)와 같은 이름, 같은 필드, 같은 동작, 같은 문구다.

## 범위
- 할 것:
  - 화면: 설정(G1), 내 프로필(G4), 다음 가족장(G5), 탈퇴 확인(G6), 로그아웃 다이얼로그 (화이트, 다크, 큰 글자)
  - 가족 탭과 가족 시작(B1)의 톱니바퀴를 설정에 연결
  - `:core:data`: `ApiClient`·`MockApiClient`의 `updateProfile`·`logout`·`withdraw`, `AccountRepository`, `LoginProviderStore`, `LastFamilyStore.clear()`
  - `:core:domain`: `NextLeader`, `WithdrawalPlan`, `LeaderChoice`
  - 로그아웃과 탈퇴 뒤 늦게 온 가족 요청의 결과 버리기
- 안 할 것: iOS #34의 "안 할 것"과 같다(FCM, 소셜 SDK의 토큰 해지, `최신` 표시, 전역 401, 실제 API).
- 먼저 필요: #34, #35 (병합됨)

## 수용 기준
번호, 상황, 결과, 근거는 iOS #34의 AC-1~AC-28과 같다. 아래 AC만 Android에 맞게 읽는다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 (Android) | 설정과 그 위의 화면에서 화면 위 뒤로 버튼이나 시스템 뒤로 가기를 쓴다 | 앞 화면으로 돌아간다. 가족 탭에서 연 설정은 탭 바를 덮는다 | 04 5절, 14-components 12절 플랫폼 메모 |
| AC-4 (Android) | 알림 줄을 누른다 | `Settings.ACTION_APP_NOTIFICATION_SETTINGS`로 이 앱의 알림 설정을 연다 | #36 본문, 05-prompts 8-Android |
| AC-6 (Android) | 설정이 다시 보인다(앱이 앞으로 옴, 내 프로필에서 돌아옴) | 내 정보를 다시 불러온다. 실패해도 이미 보인 값은 그대로다 | architecture.md 상태와 데이터 흐름 |
| AC-15 (Android) | #34 AC-15와 같다 | 탭 화면, 반려동물 등록, 참여 확인을 열지 않고 마지막으로 본 가족을 다시 쓰지 않는다 | #34 AC-15 |
| AC-18 (Android) | 탈퇴 준비 중에 설정을 떠난다 | 늦게 온 계획은 화면을 열지 않는다 | `.claude/rules/android.md` 화면 닫기 |

## 데이터와 API
iOS #34의 "데이터와 API"와 같다. Kotlin의 이름은 다음과 같다.

| 타입·함수 | 모듈 |
|---|---|
| `ApiClient.updateProfile(nickname, icon): Member`, `logout(refreshToken)`, `withdraw(nextLeaders)`, `ApiError.NextLeaderRequired` | `:core:data` |
| `AccountRepository`, `WithdrawOutcome`, `LoginProviderStore`(값 `KAKAO`·`APPLE`, 키 `loginProvider`) | `:core:data` |
| `NextLeader(familyId, memberId)`, `WithdrawalPlan`, `LeaderChoice`, `WithdrawDraft` | `:core:domain` |

## AI가 정한 것
- iOS #34의 "AI가 정한 것"을 그대로 따른다. 아래는 Android에서 달라지는 것이다.
- 경로는 `SettingsRoute`(`Settings`, `MyProfile`, `NextLeader`, `Withdraw`)다. `FamilyTabHost`와 `FamilyHost`의 `NavHost`가 같은 목적지를 쌓는다. 경로 인자에는 닉네임과 가족 이름을 담지 않는다. 내 프로필의 회원과 `WithdrawDraft`는 `AppFlow`가 메모리에 들고, 값이 없으면(프로세스를 다시 만듦) 화면은 설정으로 돌아간다. 저장 상태에 개인정보를 남기지 않기 위해서다.
- 화면 이동 요청은 뷰모델이 `AppFlow`에 하고 호스트가 `Channel`로 받는다(#35와 같은 방식).
- 로그인 수단은 마지막 가족과 같은 설정 DataStore(`yak_settings`)에 둔다. Android에는 App Group이 없다.
- 세션 세대 값은 두 곳에 있다. `AppFlow.session`은 로그아웃 전에 보낸 요청의 결과로 화면을 여는 것을 막는다. `LastFamilyStore.generation`은 `clear()`마다 늘고, `FamilyRepository`는 요청 앞뒤의 값이 다르면 마지막 가족을 저장하지 않는다. Android의 액티비티 범위 뷰모델은 로그아웃 뒤에도 남아 만들 때의 값을 쓰지 않는다(iOS와 결과가 같다).
- 서버 로그아웃과 탈퇴 요청은 화면을 떠나도 끝까지 보낸다(액티비티 범위의 `FamilyRequestGate.detach`). 로그아웃은 로그인 화면으로 먼저 가므로 `viewModelScope`로는 끝나지 않는다.
- 앱 버전은 `BuildConfig.VERSION_NAME`이다.
- 디버그 인텐트 값은 `--es yakScreen settings|myProfile|nextLeader|withdraw`다. `withdraw`는 `--ez yakFillSample true`면 체크한 G6이다. 가족 탭 위에 쌓아 연다.
