# Spec: Android 가족 탭, 초대 코드, 구성원, 내보낸 사람

- 상태: 승인
- 티켓: #35
- 관련: iOS 짝 `docs/spec/33-ios-family-tab.md`, `docs/05-prompts.md` 8-Android, `docs/04-native-spec.md` 5절 가족 탭과 설정·6절·9절, `policy/family.md` FAM-5·9·11·12·14·15·20, `policy/pet.md` PET-5·10, 위키 `features/family.md`, `design/10-exceptions-and-copy.md` 0절·2절·7절, 화면 App-5-Family·App-5-FamilyNew·App-5-FamilyMember·G9-MemberMenu·G8-Blocked·Z3-FamilyDialogs, 백엔드 `docs/spec/59-family-member-list.md`·`60-invite-code.md`·`62-member-removal.md`·`89-invite-code-single.md`, Android 앞 티켓 `docs/spec/20-android-family-start.md`, `docs/architecture.md`

## 목표
구성원이 가족 탭에서 구성원과 반려동물을 본다. 가족장은 초대 코드를 만들어 보내고, 구성원을 내보내고, 내보낸 사람의 차단을 푼다. 가족장이 아닌 구성원에게는 관리 버튼이 보이지 않는다. iOS(#33)와 같은 이름, 같은 필드, 같은 동작, 같은 문구다.

## 범위
- 할 것:
  - 화면: 가족 탭(App-5-Family, App-5-FamilyNew, App-5-FamilyMember), 구성원 메뉴 시트(G9), 내보낸 사람(G8), 다이얼로그 셋(Z3의 내보내기, 차단 풀기, 새 코드) (화이트, 다크, 큰 글자)
  - 가족 탭에서 반려동물 등록(B3, 뒤로 가기 있음)
  - `:core:domain`: `FamilyMember`, `BannedMember`, `InviteCountdown`
  - `:core:data`: 가족 탭 API(`ApiClient`, `MockApiClient`), `FamilyRepository`의 가족 탭 함수, `FamilyOverview`
  - `:core:designsystem`: `ListRow`의 `titleColor`, 꽉 찬 작은 버튼의 좌우 8(iOS #33과 같음)
- 안 할 것: iOS #33의 "안 할 것"과 같다. Android 짝 티켓 번호로 적는다.
  - 반려동물 프로필, 별로 보내기, 삭제, 별이 된 아이들 화면: #66. 이번에는 반려동물 줄과 `별이 된 아이들` 줄을 보여 주고, 누르면 아무것도 하지 않는다.
  - 가족 이름 바꾸기, 가족 삭제: #67. 이번에는 두 줄을 가족장에게 보여 주고, 누르면 아무것도 하지 않는다.
  - 약 삭제를 가족장에게만 보이기(RX-18): #27
  - 설정 화면: #36. 톱니바퀴를 보여 주고, 누르면 아무것도 하지 않는다.
  - 카카오 SDK로 보내는 카카오톡 공유: #41. 이번에는 10-exceptions 2절의 "카카오톡이 없으면" 동작인 시스템 공유 시트(`Intent.ACTION_SEND` 고르기 창)로 같은 메시지를 보낸다.
  - 보고 있던 가족에서 내보내져 가족 탭이 404를 받는 경우: #39. 이번에는 전체 화면 오류(AC-23)다.
  - 실제 API(#44), 새 구성원 푸시(NOTI-5, #43)
- 먼저 필요: #33 (병합됨), #20 (병합됨)

## 수용 기준
번호와 결과는 iOS 짝(#33)과 같다. 결과가 iOS와 다른 곳만 "Android" 표시를 붙인다. "관리 실패 토스트", "가족장 아님 처리"의 뜻은 iOS #33과 같다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 가족 탭을 연다 | 위에 지금 가족 이름과 아래 화살표, 오른쪽 위 톱니바퀴가 있다. 가족 이름을 누르면 가족 바꾸기 시트(B7)가 열린다 | App-5-Family, 04 6절, #20 AC-33 |
| AC-2 | 가족장이 가족 탭을 본다. 쓸 수 있는 초대 코드가 있다 | 초대 코드 카드: `초대 코드`, 시계 아이콘과 남은 시간, 코드 6칸, `복사`, `카카오톡으로 보내기`, `새 코드 만들기`가 있다 | FAM-9, FAM-11, App-5-Family |
| AC-3 | 남은 시간이 1시간 이상이다 / 1시간 아래다 | `{h}시간 {m}분 남았어요`(sub) / `{m}분 남았어요`(warn 색)다. 분은 남은 초를 올림한다. 분이 바뀌면 글자가 바뀐다 | FAM-5, 10-exceptions 2절 |
| AC-4 | 가족 탭을 연 채 코드가 만료된다 | 카드가 코드 만들기 전 모양(AC-5)으로 바뀌고 설명이 `코드 기간이 지났어요. 새 코드를 만들어 주세요`다 | FAM-5, 10-exceptions 2절 |
| AC-5 | 가족장이 가족 탭을 본다. 쓸 수 있는 코드가 없다 | 카드: `가족을 초대해요` / `코드를 만들면 24시간 동안 여러 명이 같은 코드로 참여할 수 있어요.`, `초대 코드 만들기`(primary) | FAM-12, App-5-FamilyNew, 10-exceptions 2절 |
| AC-6 | `초대 코드 만들기`를 누른다 | 코드를 만들어 AC-2의 카드를 보여 준다. 요청이 끝나기 전에 다시 눌러도 요청은 하나다 | FAM-12, 백엔드 spec 89 AC-3 |
| AC-7 | `복사`를 누른다 | 코드를 클립보드에 넣고 토스트 `초대 코드를 복사했어요` | 10-exceptions 2절 |
| AC-8 | `카카오톡으로 보내기`를 누른다 (Android) | 시스템 공유 고르기 창에 `{닉네임}이 약먹었개 {가족}에 초대했어요. 초대 코드 {코드} · 24시간 동안 쓸 수 있어요`를 담아 연다. `{닉네임}`은 나다 | 10-exceptions 2절 |
| AC-9 | `새 코드 만들기`를 누른다 | 다이얼로그 `새 코드를 만들까요?` / `지금 코드 {코드}는 바로 쓸 수 없게 돼요.`, `그만두기`·`새 코드 만들기`. `새 코드 만들기`는 새 코드를 만들어 카드에 보여 준다. `그만두기`는 그대로 둔다 | FAM-12, Z3, 10-exceptions 2절 |
| AC-10 | 가족장이 아닌 구성원이 가족 탭을 본다 | 초대 코드 카드 대신 배너 `초대 코드는 가족장 {닉네임}이 만들고 보내 줘요.`가 있다. 구성원의 `⋯`, `더 보기` 제목, `내보낸 사람`, `가족 이름 바꾸기`, `가족 삭제`가 없다. 초대 코드와 내보낸 사람을 요청하지 않는다 | FAM-9, FAM-20, App-5-FamilyMember, 10-exceptions 2절 |
| AC-11 | 구성원 목록을 본다 | `구성원 {n}명`, 가족장이 첫 줄이고 나머지는 서버 순서다. 줄마다 회원 아이콘과 닉네임이 있다. 나에게는 ` (나)`, 가족장에게는 왕관 배지 `가족장`이 붙는다 | FAM-20, App-5-Family, App-5-FamilyMember |
| AC-12 | 가족장이 구성원 목록을 본다 | 자기 줄을 뺀 줄마다 오른쪽에 `⋯`가 있다. 누르면 구성원 메뉴 시트(G9)가 열린다 | FAM-9, FAM-14, App-5-Family, G9 |
| AC-13 | 구성원 메뉴 시트를 본다 | 회원 아이콘, 닉네임, `{M}월 {d}일에 참여했어요`(참여 시각이 있을 때), 빨강 `{가족}에서 내보내기` / `내보내면 같은 코드로 다시 참여할 수 없어요`, `닫기`가 있다 | FAM-14, G9 |
| AC-14 | `{가족}에서 내보내기`를 누른다 | 시트가 닫히고 다이얼로그 `{닉네임}을 내보낼까요?` / `{닉네임}은 {가족}을 더 볼 수 없고, 초대 코드로도 다시 참여할 수 없어요. {닉네임}이 남긴 기록은 남아요.`, `그만두기`·`내보내기`(빨강) | FAM-14, Z3, 10-exceptions 2절 |
| AC-15 | 다이얼로그에서 `내보내기`를 누른다 | 그 줄이 바로 사라지고 토스트 `{닉네임}을 내보냈어요`. 가족장에게는 `내보낸 사람`의 수가 하나 는다 | FAM-14, 10-exceptions 2절, architecture.md 상태와 데이터 흐름 |
| AC-16 | 내보내기가 실패한다 | 오프라인·5xx: 줄을 되돌리고 관리 실패 토스트. `다시 시도`는 같은 사람을 다시 내보낸다. 403: 가족장 아님 처리. 404: 가족 탭을 다시 불러온다 | 10-exceptions 7절, 백엔드 spec 62 AC-3·AC-4 |
| AC-17 | 반려동물 목록을 본다 | `반려동물`, 오른쪽 `+ 등록`. 별로 보내지 않은 반려동물마다 아바타, 이름, `{강아지/고양이} · 약 {n}개`, 오른쪽 화살표가 있다. `{n}`은 그 반려동물의 끝나지 않은 처방 수다 | PET-10, App-5-Family |
| AC-18 | 별로 보내지 않은 반려동물이 없다 | 점선 카드에 마스코트, `아직 등록한 반려동물이 없어요`, `반려동물 등록하기`가 있다 | App-5-FamilyNew |
| AC-19 | `+ 등록`이나 `반려동물 등록하기`를 누른다 (Android) | 반려동물 등록 화면(B3)이 뒤로 가기와 함께 열린다. `나중에 할게요`는 없다. 화면 위 뒤로 버튼과 시스템 뒤로 가기 모두 가족 탭으로 돌아간다. 등록하면 가족 탭으로 돌아오고 목록에 새 반려동물이 있다. 등록 규칙과 오류는 #20 AC-11~AC-16과 같다 | PET-3, PET-4, PET-5, PET-8, B3, 14-components 12절 플랫폼 메모 |
| AC-20 | 가족 탭의 아래쪽을 본다 | 가족장: `더 보기` 아래 `별이 된 아이들` / `{n}마리`, `내보낸 사람` / `{n}명 · 가족장에게만 보여요`, `가족 이름 바꾸기`, 빨강 `가족 삭제` / `다른 구성원이 없을 때만 할 수 있어요`. 구성원: 반려동물 목록 바로 아래 `별이 된 아이들` / `{n}마리`만 있다 | FAM-9, FAM-20, PET-10, App-5-Family, App-5-FamilyMember |
| AC-21 | 가족장이 `내보낸 사람`을 누른다 (Android) | 내보낸 사람 화면(G8): 앱 바 `내보낸 사람`, 설명 `내보낸 사람은 초대 코드로 다시 참여할 수 없어요. 차단을 풀면 코드로 다시 참여할 수 있어요. 바로 가족이 되지는 않아요.`, 사람마다 회원 아이콘, 닉네임, `{M}월 {d}일에 내보냈어요`(내보낸 시각이 있을 때), `차단 풀기`. 화면 위 뒤로 버튼과 시스템 뒤로 가기 모두 가족 탭으로 돌아간다 | FAM-15, FAM-20, G8 |
| AC-22 | `차단 풀기`를 누른다 | 다이얼로그 `{닉네임}의 차단을 풀까요?` / `풀면 초대 코드로 다시 참여할 수 있어요. 바로 가족이 되지는 않아요.`, `그만두기`·`차단 풀기`. `차단 풀기`를 누르면 그 줄이 바로 사라진다. 실패는 AC-16과 같다 | FAM-15, Z3, 10-exceptions 2절 |
| AC-23 | 가족 탭이나 내보낸 사람을 불러오지 못한다 | 전체 화면 오류 `잠시 문제가 생겼어요` / `잠시 뒤에 다시 시도해 주세요.`, `다시 시도` | 10-exceptions 7절 |
| AC-24 | 가족 탭이 다시 불러온다 (Android) | 탭을 열 때, 앱이 앞으로 올 때(`ON_START`), 지금 가족이 바뀔 때, 반려동물 등록이나 내보낸 사람에서 돌아올 때 | architecture.md 상태와 데이터 흐름 |
| AC-25 | 초대 코드, 닉네임, 반려동물 이름을 다룬다 | 로그에 남기지 않는다 | architecture.md 보안의 기본 |
| AC-26 | [화면] App-5-Family, App-5-FamilyNew, App-5-FamilyMember, G9-MemberMenu, G8-Blocked, Z3-FamilyDialogs(내보내기, 차단 풀기, 새 코드)를 화이트·다크·큰 글자로 본다 | 시안 PNG(`design/screens/`, `dark/`)와 같다. 큰 글자에서 글자가 잘리지 않고 화면이 스크롤된다 | 화면 ID |

## 데이터와 API
iOS #33의 "데이터와 API"와 같다. Kotlin의 이름만 적는다.

### ApiClient에 더하는 것
| 함수 | 결과 | 오류 | 백엔드 |
|---|---|---|---|
| `members(familyId)` | `List<FamilyMember>` | 404, 5xx | spec 59 |
| `invite(familyId)` (있음, 바꿈) | `Invite?`. 만료된 코드는 null | 403, 404, 5xx | spec 89 AC-1·AC-2 |
| `createInvite(familyId)` | `Invite`. 이전 코드는 쓸 수 없다 | 403, 404, 5xx | spec 89 AC-3 |
| `removeMember(familyId, memberId)` | 없음 | 403, 404, 409, 5xx | spec 62 AC-1~AC-4 |
| `bans(familyId)` | `List<BannedMember>` | 403, 404, 5xx | spec 62 AC-8 |
| `unban(familyId, memberId)` | 없음 | 403, 404, 5xx | spec 62 AC-9·AC-10 |

### 모델 (`:core:domain`, `@Serializable data class`)
| 타입 | 필드 |
|---|---|
| `FamilyMember` | `id`, `nickname`, `icon`, `leader`, `joinedAt: Instant?` |
| `BannedMember` | `id`, `nickname`, `icon`, `bannedAt: Instant?` |

### 모듈에 두는 것
| 타입 | 모듈 | 맡는 일 |
|---|---|---|
| `InviteCountdown`, `InviteRemaining` | `:core:domain` | 남은 시간(`HoursAndMinutes`, `Minutes`, `Expired`)과 다음에 글자가 바뀌는 시각. 순수 함수 |
| `FamilyOverview`, `PetOverview` | `:core:data` | 가족 탭 한 장. iOS와 같은 필드 |
| `FamilyRepository` | `:core:data` | `overview(familyId, today)`, `createInvite(familyId)`, `remove(familyId, memberId)`, `bans(familyId)`, `unban(familyId, memberId)` |

### 목
iOS #33의 "목"과 같다. 시드의 회원 아이콘(태풍 `cloud`, 누나 `sun`, 엄마 `flower`, 아빠 `leaf`), 회원 `민수`(`star`, 콩이네에서 오늘의 3일 전 오전 10시에 내보내짐), 참여 시각, 권한(403·404·409), `createInvite`의 코드 규칙, 약과 처방의 가족별 거르기(콩이네가 아니면 빈 목록), `simulateFreshFamily()`, `simulateInvite(familyId, code, expiresAt)`가 같다. 차단 목록은 iOS처럼 시드의 `bans`(가족 ID별, 내보낸 순서와 시각)가 든다.

## AI가 정한 것
- iOS #33의 "AI가 정한 것"을 그대로 따른다: 참여·내보낸 시각이 없으면 그 줄을 보이지 않음, 남은 분의 올림과 경계, 만료 문구는 연 채 만료됐을 때만, 시스템 공유, 관리 실패는 토스트, 내보내기·차단 풀기는 낙관적 반영과 되돌림(새 코드는 응답 뒤), 404는 토스트 없이 다시 불러오기, 불러오기 실패 문구, 시안의 초대 카드, 시안 PNG의 글자, 약 수의 기준, 구성원 순서, `내보낸 사람` 줄은 0명이어도 보임.
- `FamilyMember`, `BannedMember`, `InviteCountdown`은 모델과 순수 함수라 `:core:domain`에 둔다. `FamilyOverview`는 iOS `FamilySummary`와 같이 저장소가 만드는 값이라 `:core:data`의 `family/`에 둔다(spec #20의 `FamilySummary`와 같은 나눔).
- 화면 이동: 탭 화면 전체를 시작 경로로 두는 Navigation Compose의 `NavHost`(`FamilyTabHost`)를 `MainHost`에 둔다. 경로는 `FamilyTabRoute.Tabs`(시작, 탭 화면), `FamilyTabRoute.Blocked`, `FamilyTabRoute.PetRegister`다. iOS의 `FamilyTabRoute`(`blocked`, `petRegister`)에 Navigation Compose가 요구하는 시작 경로 `Tabs`를 더했다(spec #20의 `FamilyStart`와 같음). 쌓은 화면은 탭 바를 덮는다(iOS가 탭 바를 숨기는 것과 같은 결과). `NavHost`는 지금 가족의 ID로 `key`를 둬 가족이 바뀌면 경로를 비운다(iOS "지금 가족이 바뀌면 비운다"). 앞 가족의 호스트가 사라질 때는 쌓은 화면을 모두 꺼내 그 뷰모델을 지운다. 화면 회전처럼 액티비티를 다시 만들 때는 그대로 둔다.
- 뷰모델이 정한 이동(가족 탭에서 연 반려동물 등록이 끝남, 내보낸 사람이 403을 받음)은 `AppFlow`가 `FamilyTabNavRequest`(`PetRegistered`, `BlockedForbidden`)를 `Channel`로 내보내고 `FamilyTabHost`가 받아 처리한다(spec #20의 `FamilyNavRequest`와 같은 방식). `PetRegistered`는 맨 위가 반려동물 등록일 때만 꺼낸다. `BlockedForbidden`은 가족 탭으로 돌아가고, 가족 탭이 다시 불러올 때 `AppFlow.consumeFamilyTabForbidden()`으로 그 표시를 꺼내 `가족장만 할 수 있어요` 토스트를 띄운다(iOS `notifyForbidden()`와 같은 결과).
- `PetRegisterViewModel`의 보조 주입에 `origin: PetRegisterOrigin`(`SETUP`, `FAMILY_TAB`)을 더한다. `FAMILY_TAB`이면 `나중에 할게요` 대신 뒤로 버튼이 있고, 등록하는 동안에는 앱 바와 시스템 뒤로 가기를 모두 막고, 등록하면 `AppFlow.petRegisteredFromFamilyTab()`을 부른다. iOS의 `onBack`, `onFinished`와 같다. 뷰모델 키는 `"${origin}-${family.id}"`다.
- 클립보드와 공유는 `:app`의 `platform/InviteSender`(인터페이스, `copy(code)`, `share(inviterWithParticle, familyName, code)`)를 뷰모델에 주입한다. 뷰모델의 화면 상태에 문구를 두지 않으므로 공유 문구는 `SystemInviteSender`가 문구 키 `family_tab_invite_share`로 만든다. 구현 `SystemInviteSender`는 `ClipboardManager`와 `Intent.createChooser(ACTION_SEND)`를 쓰고, 복사한 코드에 민감 표시(`android.content.extra.IS_SENSITIVE`)를 붙여 클립보드 미리보기에서 가린다(iOS가 클로저를 주입하는 것과 같다). 테스트는 가짜를 쓴다.
- 남은 시간의 기다림은 `viewModelScope`의 `delay`(다음 바뀌는 시각 − 주입한 `Clock`의 지금)다. 테스트는 `SchedulerClock`을 쓴다.
- 토스트는 `FamilyUiState.toast`(`FamilyTabToast`: 문구, `id`, `retry`)에 두고 화면이 `LocalToastState`로 띄운 뒤 `FamilyAction.ToastShown(id)`로 지운다(iOS `consumeToast()`와 같다). 기존 `flow.FamilyToast`(가족 흐름의 토스트)와 이름이 겹쳐 가족 탭의 것은 `FamilyTabToast`로 한다. 다시 시도가 없는 토스트의 아이콘은 iOS와 같은 check다.
- 다이얼로그와 시트는 `AppDialog`, `AppSheet`가 따로 창(`OverlayWindow`)을 띄워 탭 바를 덮는다. 그래서 iOS `FamilyTabModals`, `FamilyTabSession`(탭 바 위를 덮으려고 둔 것)은 만들지 않고 각 화면이 띄운다.
- 디버그 실행 인자는 iOS와 같은 뜻의 인텐트 추가 값이다: `--es yakScreen family|familyNew|memberMenu|blocked`, `--es yakMember mom`(App-5-FamilyMember), `--ez yakFillSample true`(콩이네 코드 `KG4A2P`, 23시간 12분 남음), `--es yakDialog kick|unban|newCode`. 가족 탭 화면은 마지막으로 본 가족을 콩이네로 저장하고 연다. 읽는 코드는 `app/src/debug`에 있다.
- 가족 탭만 쓰는 크기(구성원 메뉴의 회원 아이콘 48)는 iOS와 같은 이름 `FamilyLayout.menuAvatar`로 둔다.
