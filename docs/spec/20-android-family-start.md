# Spec: Android 가족 시작, 만들기, 참여, 바꾸기

- 상태: 승인
- 티켓: #20
- 관련: iOS 짝 `docs/spec/18-ios-family-start.md`, `docs/05-prompts.md` 3-Android, `docs/04-native-spec.md` 5절 에픽 2·6절·9절·11절, `policy/family.md` FAM-3·5·8·10·11·13·14·19·21, `policy/pet.md` PET-3·4·8·10·11, `policy/notification.md` NOTI-5·6·7, 위키 `features/family.md`·`features/pet.md`, `design/10-exceptions-and-copy.md` 0절·2절·3절·7절, `design/12-motion-and-interactions.md` M12, 화면 B1-FamilyStart·B4-FamilyName·B3-PetRegister·B2-JoinCode·B5-JoinConfirm·B6-Kicked·B7-FamilySwitch, `docs/architecture.md`, ADR-0004, ADR-0009, ADR-0010, `docs/spec/19-android-login-signup.md`

## 목표
속한 가족이 없는 회원이 가족을 만들어 반려동물을 등록하거나, 초대 코드로 가족에 참여한다. 여러 가족에 속한 회원은 볼 가족을 바꾸고, 앱은 마지막으로 본 가족을 다음에 다시 연다. 내보내진 회원은 앱을 열 때 안내를 본다. iOS(#18)와 같은 이름, 같은 필드, 같은 동작, 같은 문구다.

## 범위
- 할 것:
  - 화면 7개: B1-FamilyStart, B4-FamilyName, B3-PetRegister, B2-JoinCode, B5-JoinConfirm, B6-Kicked, B7-FamilySwitch (화이트, 다크, 큰 글자)
  - 흐름: FamilyStart → FamilyName → PetRegister → 오늘, FamilyStart → JoinCode → JoinConfirm → 오늘(04 6절). B7의 `새 가족 만들기`, `코드로 참여`도 같은 흐름이다.
  - `:core:domain`: `InviteCheck`, `RemovalNotice`, `PetIcons`
  - `:core:data`: 가족·반려동물 API(`ApiClient`, `MockApiClient`), `ApiError`의 세 경우, `FamilySummary`, `LastFamilyStore`, `InMemoryLastFamilyStore`, `FamilyRepository`, `PetRepository`
  - `:app`: `DataStoreLastFamilyStore`(Preferences DataStore), 뷰모델 7개, `AppFlow`의 가족 흐름, 디버그 실행 인자
  - `:core:designsystem`: `AppTopBar`의 글자 행동 색, `CodeInput`의 잠금과 처음 포커스(iOS #18과 같음)
  - 오늘 화면 위의 가족 이름 버튼(B7을 연다)
- 안 할 것: iOS #18의 "안 할 것"과 같다. Android 짝 티켓 번호로 적는다.
  - 오늘 화면의 내용(머리 영역, 복용 목록): #23. 이번에는 가족 이름 버튼만 둔다. B7 뒤의 오늘 화면은 비교하지 않는다.
  - B1 오른쪽 위 설정 화면: #36. 이번에는 톱니바퀴를 보여 주고, 누르면 아무것도 하지 않는다. #36 본문에 연결할 일을 적는다.
  - 남은 기회 안내 `2번 더 틀리면 10분 동안 입력할 수 없어요`: 백엔드 spec 63이 남은 횟수를 내려 주지 않는다.
  - 초대 코드 만들기와 가족 관리, 반려동물 수정·별로 보내기·추가 등록: #35
  - 로그아웃할 때 마지막으로 본 가족 지우기: #36
  - 앱이 앞으로 올 때 내보내짐 안내 다시 확인, 보고 있던 가족이 404인 경우: #39
  - 실제 API(#44), 새 구성원 푸시(NOTI-5, #43)
- 먼저 필요: #18 (병합됨), #19 (병합됨)

## 수용 기준
번호는 iOS 짝(#18)과 같다. 결과가 iOS와 다른 곳만 "Android" 표시를 붙인다. "저장 실패 다이얼로그"와 "이름 규칙"의 뜻은 iOS #18과 같다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 가족 시작 화면을 연다 | 마스코트, `함께 돌볼 가족을 만들어요`, 설명 두 줄, `새 가족 만들기`, `초대 코드로 참여하기`, 오른쪽 위 톱니바퀴가 있다 | FAM-19, B1, 10-exceptions 2절 |
| AC-2 | 가족 시작 화면에서 `새 가족 만들기`, `초대 코드로 참여하기`를 누른다 (Android) | 각각 가족 이름 화면, 초대 코드 화면으로 간다. 화면 위 뒤로 버튼과 시스템 뒤로 가기 모두 가족 시작 화면으로 간다. 가족 시작 화면에서 시스템 뒤로 가기는 앱을 닫는다 | 04 6절, 14-components 12절 플랫폼 메모 |
| AC-3 | 가족 이름 화면을 처음 연다 | 칸이 비어 있고, 아래에 회색 힌트 `한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요`와 `0/30`, 추천 칩 `콩이네`·`우리 가족`·`본가`가 있다. `가족 만들기`가 꺼져 있다 | FAM-10, B4 |
| AC-4 | 추천 칩을 누른다 | 칸에 칩의 글자가 들어간다 | B4 |
| AC-5 | 가족 이름에 MEM-8 밖의 문자가 있다 | 입력을 멈추고 0.4초 뒤 칸 아래에 `한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요`를 빨강으로 보여 준다 | FAM-10, MEM-8, 10-exceptions 0절·2절 |
| AC-6 | 가족 이름이 31자 이상이다 | 입력은 받고, 0.4초 뒤 `30자까지 쓸 수 있어요`를 보여 주고 글자 수를 빨강으로 보여 준다. 30자는 받는다 | FAM-10, 10-exceptions 2절 |
| AC-7 | 가족 이름이 비었거나 공백만 있다 | `가족 만들기`가 꺼져 있고 오류 문구는 없다. 이름 규칙에 맞으면 켜진다 | FAM-10, 10-exceptions 0절 |
| AC-8 | `가족 만들기`를 누른다 | 줄인 이름으로 가족을 만든다. 만든 회원이 가족장이다. 새 가족이 지금 가족이 되고 반려동물 등록 화면으로 간다 | FAM-8, FAM-10, `features/family.md` 가족을 만든다 |
| AC-9 | 가족을 만드는 요청이 끝나기 전에 `가족 만들기`를 다시 누른다 | 요청을 한 번만 보낸다 | 백엔드 spec 58 범위 |
| AC-10 | 가족을 만드는 요청이 오프라인이나 5xx로 실패한다 | 저장 실패 다이얼로그. `다시 시도`는 같은 이름으로 다시 요청한다. 적은 이름은 그대로다 | 10-exceptions 7절 |
| AC-11 | 반려동물 등록 화면을 처음 연다 | 종류는 `강아지`, 아이콘은 고르지 않음, 이름은 빈 칸, `등록하기`는 꺼짐이다. 오른쪽 위에 `나중에 할게요`가 있다 | PET-4, PET-11, B3 |
| AC-12 | 종류를 바꾼다 | 아이콘 4개가 그 종류의 것으로 바뀌고 고른 아이콘이 풀린다 | PET-3, 14-components 9절 |
| AC-13 | 반려동물 이름을 적는다 | AC-5·AC-6·AC-7과 같은 규칙으로 오류와 글자 수를 보여 준다 | PET-8, 10-exceptions 3절 |
| AC-14 | 종류, 아이콘, 규칙에 맞는 이름을 정하고 `등록하기`를 누른다 | 지금 가족에 반려동물을 등록하고 그 가족의 오늘 화면으로 간다. 셋 중 하나라도 없으면 `등록하기`가 꺼져 있다 | PET-3, PET-4, PET-8 |
| AC-15 | 같은 가족에 같은 이름(영문 대소문자만 다른 이름 포함)이 있어 409로 거절된다 | 칸 아래에 `{가족}에 이미 {이름}가 있어요`를 빨강으로 보여 준다. `가`는 이름의 받침에 따라 `이`/`가`다 | PET-8, 10-exceptions 3절 |
| AC-16 | 반려동물 등록이 오프라인이나 5xx로 실패한다 | 저장 실패 다이얼로그. 고른 것과 적은 이름은 그대로다 | 10-exceptions 7절 |
| AC-17 | `나중에 할게요`를 누른다 | 반려동물 없이 그 가족의 오늘 화면으로 간다 | PET-11 |
| AC-18 | 초대 코드 화면을 처음 연다 | 빈 칸 6개, 키보드, 칸 아래 회색 `6자리를 다 넣으면 바로 확인해요`가 있다 | FAM-11, B2, 10-exceptions 2절 |
| AC-19 | 코드에 소문자, 영문·숫자가 아닌 글자를 넣는다 | 소문자는 대문자로 보여 주고, 영문·숫자가 아닌 글자는 받지 않는다 | FAM-11, 10-exceptions 2절 |
| AC-20 | 6자리를 모두 넣는다 | 바로 코드의 가족을 한 번 확인한다. 확인하는 동안 다시 보내지 않는다 | FAM-11, FAM-13 |
| AC-21 | 확인이 404로 거절된다(없거나 만료되거나 다시 발급 전의 코드) | 칸이 빨강으로 흔들리고(M12) 칸 아래에 `없는 코드예요. 다시 확인해 주세요`를 보여 준다. 칸은 비고, 다시 입력하면 오류가 사라진다 | FAM-5, FAM-21, 10-exceptions 2절, 백엔드 spec 61 AC-4 |
| AC-22 | 확인이 403 `FAMILY_BANNED`로 거절된다 | AC-21처럼 보이고 문구는 `이 가족에 참여할 수 없어요. 가족장에게 확인해 주세요.`다 | FAM-14, `features/family.md` 문구 |
| AC-23 | 확인 결과 이미 참여한 가족이다 | 다이얼로그 `이미 참여한 가족이에요` / `{가족} 화면으로 이동할게요.`, 버튼 `확인`. 누르면 그 가족을 지금 가족으로 바꾸고 오늘 화면으로 간다 | FAM-13, 10-exceptions 2절 |
| AC-24 | 확인 결과 참여하지 않은 가족이다 | 참여 확인 화면으로 간다 | FAM-13 |
| AC-25 | 확인이나 참여가 429 `FAMILY_INVITE_ATTEMPT_LIMITED`로 거절된다 | 칸을 잠그고 `코드를 5번 틀려서 10분 동안 입력을 막았어요`와 `{m}분 {s}초 뒤에 다시 입력할 수 있어요`를 보여 준다. 남은 시간은 1초마다 줄고, 풀리는 시각이 되면 잠금이 풀리고 칸이 빈다 | FAM-21, 10-exceptions 2절, 백엔드 spec 63 |
| AC-26 | 확인이 오프라인이나 5xx로 실패한다 | 저장 실패 다이얼로그. `다시 시도`는 같은 코드로 다시 확인한다 | 10-exceptions 7절 |
| AC-27 | 참여 확인 화면을 본다 | `이 가족에 참여할까요?`, 가족 이름과 `초대 코드 {코드}` 카드, 안내 `참여하면 이 가족이 남긴 지난 복용 기록도 함께 봐요.`, `참여하기`, `다른 코드 입력하기`가 있다 | FAM-13, FAM-18, B5, 10-exceptions 2절 |
| AC-28 | `참여하기`를 누른다 | 그 가족에 참여하고, 그 가족을 지금 가족으로 바꿔 오늘 화면으로 간다. 토스트 `{가족}에 참여했어요`를 보여 준다. 요청은 한 번만 보낸다 | FAM-13, NOTI-5, 10-exceptions 2절 |
| AC-29 | `다른 코드 입력하기`나 뒤로 가기를 누른다 | 빈 초대 코드 화면으로 돌아간다 | FAM-13, B5 |
| AC-30 | 참여가 404, 403 `FAMILY_BANNED`로 거절된다 | 초대 코드 화면으로 돌아가 AC-21, AC-22처럼 보여 준다. 429는 AC-25다. 오프라인이나 5xx는 저장 실패 다이얼로그다 | FAM-14, FAM-21, 백엔드 spec 61·62·63 |
| AC-31 | 로그인한 회원이 앱을 열고, 확인하지 않은 내보내짐 안내가 있다 | 스플래시 뒤 내보내짐 화면: `가족에서 내보내졌어요` / `{가족}의 기록은 더 볼 수 없어요.` `다시 참여하려면 가족장에게 확인해 주세요.`, 버튼 `확인` | NOTI-6, B6, 10-exceptions 2절, 백엔드 spec 62 AC-12 |
| AC-32 | 내보내짐 화면에서 `확인`을 누른다 | 그 안내를 확인 처리한다. 안내가 더 있으면 다음 가족의 내보내짐 화면이다. 없으면 속한 가족이 있을 때 AC-34의 가족의 오늘 화면, 없을 때 가족 시작 화면으로 간다 | NOTI-6, FAM-19, 10-exceptions 2절 |
| AC-33 | 오늘 화면 위의 가족 이름을 누른다 | 가족 바꾸기 시트: `볼 가족을 골라요`, 가족마다 이름과 `구성원 {n}명 · 반려동물 {m}마리`(가족장이면 ` · 가족장`), 지금 가족에 체크, 안내 `어느 가족을 보고 있든 모든 가족의 알림을 받아요`, `새 가족 만들기`·`코드로 참여`가 있다. 반려동물 수에 별로 보낸 반려동물은 없다 | FAM-3, NOTI-7, PET-10, B7 |
| AC-34 | 시트에서 다른 가족을 누른다 | 시트가 닫히고 그 가족이 지금 가족이 된다. 마지막으로 본 가족으로 저장한다 | FAM-3, 05-prompts 3-Android |
| AC-35 | 시트에서 `새 가족 만들기`, `코드로 참여`를 누른다 | 시트가 닫히고 각각 가족 이름 화면, 초대 코드 화면이 열린다. 첫 화면에서 뒤로 가면 오늘 화면이다. 끝까지 하면 AC-14·AC-17·AC-23·AC-28처럼 그 가족의 오늘 화면이다 | FAM-3, `features/family.md` 다른 가족으로 바꾼다 |
| AC-36 | 가족이 있는 회원이 앱을 연다 | 마지막으로 본 가족에 아직 속해 있으면 그 가족, 아니면 목록의 첫 가족의 오늘 화면을 연다 | 04 6절, 05-prompts 3-Android |
| AC-37 | 지금 가족이 바뀐다(만들기, 참여, 이미 참여, 고르기, 앱 열기) (Android) | 그 가족 ID를 Preferences DataStore에 저장한다 | 05-prompts 3-Android, 04 11절, architecture.md 저장, ADR-0010 |
| AC-38 | 초대 코드, 가족 이름, 반려동물 이름을 다룬다 | 로그에 남기지 않는다 | architecture.md 보안의 기본 |
| AC-39 | [화면] B1-FamilyStart, B4-FamilyName, B3-PetRegister, B2-JoinCode, B5-JoinConfirm, B6-Kicked, B7-FamilySwitch(시트 부분)를 화이트·다크·큰 글자로 본다 | 시안 PNG(`design/screens/`, `dark/`)와 같다. 큰 글자에서 글자가 잘리지 않고 화면이 스크롤된다 | B1~B7 |

## 데이터와 API
iOS #18의 "데이터와 API"와 같다. Kotlin의 이름만 적는다.

### ApiClient에 더하는 것
| 함수 | 결과 | 오류 |
|---|---|---|
| `createFamily(name)` | `Family` | 400, 5xx |
| `checkInvite(code)` | `InviteCheck(familyId, familyName, joined)` | 404, 403 `FamilyBanned`, 429 `InviteLimited(until)`, 5xx |
| `joinFamily(familyId, code)` | `Family` | 404, 403 `FamilyBanned`, 429 `InviteLimited(until)`, 5xx |
| `registerPet(familyId, species, name, icon)` | `Pet` | 400, 404, 409 `PetNameDuplicated`, 5xx |
| `removalNotices()` | `List<RemovalNotice(familyId, familyName)>` | 5xx |
| `confirmRemovalNotice(familyId)` | 없음 | 404, 5xx |

- `ApiError`에 `FamilyBanned`(403 `FAMILY_BANNED`), `InviteLimited(until: Instant)`(429 `FAMILY_INVITE_ATTEMPT_LIMITED`의 `blockedUntil`), `PetNameDuplicated`(409 `PET_NAME_DUPLICATED`)를 더한다. `AppError.from`은 `FamilyBanned`를 `Forbidden`, 나머지 둘을 `Server`로 바꾼다(iOS와 같음).

### 목
iOS #18과 같다. 시드에 `자취방`(`family-studio`, 태풍·엄마, 가족장 엄마, 고양이 `나비`, 만료된 코드 `OLD123`)과 `본가`(`family-parents`, 아빠 혼자, 코드 `KG4A2P`)를 더한다. `checkInvite`, `joinFamily`, `createFamily`, `registerPet`의 규칙과 `simulateRemoval(familyId)`도 iOS와 같다. 생성자의 `failure`는 iOS `failure:`와 같다.

### 모듈에 두는 것
| 타입 | 모듈 | 맡는 일 |
|---|---|---|
| `InviteCheck`, `RemovalNotice` | `:core:domain` | `@Serializable data class`. `toString`에 가족 이름과 코드가 없다 |
| `PetIcons` | `:core:domain` | `icons(species)`, `all`: 강아지 `dog1`~`dog4`, 고양이 `cat1`~`cat4` |
| `FamilySummary` | `:core:data` | 가족, 구성원 수, 반려동물 수(별로 보낸 반려동물 뺌), 내가 가족장인지 |
| `LastFamilyStore` | `:core:data` | 인터페이스: `load(): String?`, `save(familyId)`. 테스트용 `InMemoryLastFamilyStore` |
| `FamilyRepository` | `:core:data` | `families()`, `summaries()`, `currentFamily()`(AC-36), `select(family)`(AC-37), `create(name)`, `checkInvite(code): InviteCheckOutcome`, `join(check, code): JoinOutcome`, `removalNotices()`, `confirmRemoval(notice)` |
| `InviteCheckOutcome`, `JoinOutcome` | `:core:data` | `Found`/`Joined`, `AlreadyJoined`, `InvalidCode`, `Banned`, `Limited(until)` |
| `PetRepository` | `:core:data` | `register(familyId, species, name, icon): PetRegisterOutcome`(`Registered`, `DuplicateName`) |

## AI가 정한 것
- iOS #18의 "AI가 정한 것"을 그대로 따른다: 이름 규칙은 `NicknameRules`, 빈 이름이면 버튼만 끔, 404 문구 하나, 차단 문구는 위키, 오류가 난 코드 칸은 비움, 잠금은 저장하지 않고 남은 시간은 주입한 시계(`java.time.Clock`)로 셈, 가족을 만든 직후의 반려동물 등록에는 뒤로 가기가 없음, 첫 종류는 강아지이고 아이콘은 고르지 않음, 등록한 뒤 오늘 화면, 추천 칩 셋, 앱을 열 때의 순서(토큰 → 내보내짐 안내 → 가족 목록 → 지금 가족)와 안내를 불러오지 못하면 넘어감, 내보내짐 화면의 마지막 안내 처리, B1 제목 두 줄, B1·B6의 큰 제목과 마스코트 128(모음 티켓 #46), 마지막으로 본 가족의 키 `lastFamilyId`와 값은 가족 ID 하나.
- `LastFamilyStore`, `FamilySummary`, `FamilyRepository`, `PetRepository`, 결과 enum은 `:core:data`에 둔다. iOS는 YakCore 하나지만 Android는 API와 저장소가 `:core:data`에 있다(spec #19와 같은 나눔). `InviteCheck`, `RemovalNotice`, `PetIcons`는 모델이라 `:core:domain`에 둔다.
- `DataStoreLastFamilyStore`는 `:app`의 `platform/`에 둔다. Preferences DataStore 파일 `yak_settings`의 문자열 키 `lastFamilyId`다(architecture.md 저장 "설정 DataStore"). 읽거나 쓰지 못하면 값이 없는 것으로 보고 넘어간다(iOS `UserDefaults`가 실패하지 않는 것과 같은 결과). 위젯이 나중에 같은 파일을 읽는다(04 11절).
- 화면 이동: `AppPhase`에 `KICKED`를 더한다. 가족 흐름은 Navigation Compose의 타입 있는 경로 `FamilyRoute.FamilyStart`, `FamilyRoute.FamilyName`, `FamilyRoute.JoinCode`, `FamilyRoute.JoinConfirm(familyId, familyName, joined, code)`다. iOS는 가족 시작 화면이 `NavigationStack`의 뿌리라 경로에 없지만, Navigation Compose는 시작 경로가 있어야 해 `FamilyStart`를 더한다(spec #19의 `Login`과 같음). `JoinConfirm`의 `toString`에 가족 이름과 코드가 없다.
- `AppFlow`가 iOS와 같은 상태를 든다. 화면이 지켜보는 `currentFamily`, `petSetupFamily`, `familyCover`(B7에서 덮어 연 흐름의 `FamilyEntry`), `showsFamilySwitch`, `pendingJoinRejection`은 `StateFlow`다. 한 번만 읽는 `removalNotices`와 `pendingToast`는 읽기 전용 값이다. 초대 코드 화면은 거절을 화면이 다시 보일 때 가져온다(iOS `onAppear`와 같다). 경로를 쌓는 일은 `FamilyHost`의 `NavController`가 한다. 뷰모델이 다음 화면을 정하면 `AppFlow`가 경로 요청(`FamilyNavRequest`: `ShowJoinConfirm`, `BackToJoinCode`)을 `Channel`로 내보내고 `FamilyHost`가 받아 `NavController`에 쌓는다. 뷰모델은 `NavController`를 모른다(architecture.md 계층의 책임).
- B7에서 덮어 연 흐름(iOS `fullScreenCover`)은 탭 화면 위를 덮는 전체 화면 `FamilyHost`다. 첫 화면에서 뒤로 가면(시스템 뒤로 가기 포함) 닫힌다.
- 화면을 떠나도 끝까지 둘 요청(가족 만들기, 참여, 반려동물 등록, 가족 고르기, 이미 참여한 가족으로 가기)은 `viewModelScope`가 아니라 `FamilyRequestGate`의 범위(`@ActivityRetainedScoped`, 액티비티가 완전히 끝나면 취소)에서 돈다. iOS의 "화면을 떠나도 요청을 끝까지 둔다"와 같다. 게이트의 `isBusy`가 만들기와 참여를 한 번만 보내게 한다(AC-9, AC-28). 코드 확인, 오류 지연, 잠금 카운트다운은 `viewModelScope`에서 돌아 화면을 떠나면 멈춘다.
- 인자가 있는 뷰모델(`PetRegisterViewModel`의 가족, `JoinConfirmViewModel`의 확인 결과와 코드)은 Hilt 보조 주입(`@AssistedInject`, `hiltViewModel(creationCallback)`)으로 만든다. 테스트는 생성자로 바로 만든다. `KickedViewModel`은 `AppFlow.removalNotices`를 읽는다.
- 0.4초 지연은 #19와 같이 `delay(StartTiming.ERROR_DELAY_MS)`다. 잠금의 1초는 `delay(1_000)`이고 남은 시간은 주입한 `Clock`으로 센다. 테스트는 가상 시간을 따라가는 `Clock`을 쓴다.
- 화면 상태의 목록(`FamilySwitchUiState.summaries`)은 `@Immutable` 감싸기로 둔다. `kotlinx.collections.immutable`은 라이브러리 목록에 없어 더하지 않는다(android/CLAUDE.md).
- 디버그 실행 인자는 iOS와 같은 뜻의 인텐트 추가 값이다: `--es yakScreen familyStart|familyName|petRegister|joinCode|joinConfirm|kicked|familySwitch`, `--ez yakFillSample true`(콩이네, 강아지 첫 아이콘과 콩이, 코드 `KG4A2`), `--es yakMember sister|mom|dad`, `--ez yakFail true`(목의 요청이 모두 5xx로 실패). 읽는 코드는 `app/src/debug`에 있다.
- 시스템 뒤로 가기(AC-2): 가족 시작 화면은 Navigation Compose의 기본대로 앱을 닫는다. 요청 중의 가족 이름과 참여 확인, 가족을 만든 직후의 반려동물 등록은 `BackHandler`로 뒤로 가기를 막는다. 가족 시작 단계의 반려동물 등록은 막지 않고 앱을 닫는다. 다시 열면 가족이 있어 그 가족의 오늘 화면이다(AC-36).
- 화면 이동 애니메이션은 #19와 같이 Navigation Compose의 기본(페이드)이다. B7의 덮는 흐름도 페이드로 나타난다.
- 가족 시작 화면만 쓰는 크기 값은 iOS `FamilyLayout`과 같은 이름과 값으로 `feature/family/FamilyLayout.kt`에 둔다.
