# Spec: iOS 가족 시작, 만들기, 참여, 바꾸기

- 상태: 승인
- 티켓: #18
- 관련: `docs/05-prompts.md` 3-iOS, `docs/04-native-spec.md` 5절 에픽 2·6절·9절·11절, `policy/family.md` FAM-3·5·8·10·11·13·14·19·21, `policy/pet.md` PET-3·4·8·10·11, `policy/notification.md` NOTI-5·6·7, 위키 `features/family.md`·`features/pet.md`, `design/10-exceptions-and-copy.md` 0절·2절·3절·7절, `design/12-motion-and-interactions.md` M12, 화면 B1-FamilyStart·B4-FamilyName·B3-PetRegister·B2-JoinCode·B5-JoinConfirm·B6-Kicked·B7-FamilySwitch, 백엔드 `docs/spec/58-family-create-list.md`·`61-family-join.md`·`62-member-removal.md`·`63-invite-attempt-limit.md`·`107-pet-register-list.md`, `docs/architecture.md`, ADR-0010

## 목표
속한 가족이 없는 회원이 가족을 만들어 반려동물을 등록하거나, 초대 코드로 가족에 참여한다. 여러 가족에 속한 회원은 볼 가족을 바꾸고, 앱은 마지막으로 본 가족을 다음에 다시 연다. 내보내진 회원은 앱을 열 때 안내를 본다.

## 범위
- 할 것:
  - 화면 7개: B1-FamilyStart, B4-FamilyName, B3-PetRegister, B2-JoinCode, B5-JoinConfirm, B6-Kicked, B7-FamilySwitch (화이트, 다크, 큰 글자)
  - 흐름: FamilyStart → FamilyName → PetRegister → 오늘, FamilyStart → JoinCode → JoinConfirm → 오늘(04 6절). B7의 `새 가족 만들기`, `코드로 참여`도 같은 흐름이다.
  - YakCore: 가족·반려동물 API(`ApiClient`, `MockApiClient`), `FamilyRepository`, `PetRepository`, `LastFamilyStore`(App Group `UserDefaults`)
  - 오늘 화면 위의 가족 이름 버튼(B7을 연다)
- 안 할 것:
  - 오늘 화면의 내용(머리 영역, 복용 목록): #21. 이번에는 가족 이름 버튼만 둔다. B7 뒤의 오늘 화면은 비교하지 않는다.
  - B1 오른쪽 위 설정 화면: #34. 이번에는 톱니바퀴를 보여 주고, 누르면 아무것도 하지 않는다. #34 본문에 연결할 일을 적는다.
  - 남은 기회 안내 `2번 더 틀리면 10분 동안 입력할 수 없어요`: 백엔드 spec 63이 남은 횟수를 내려 주지 않는다. 10-exceptions 2절은 "서버가 남은 횟수를 내려 주면 보여 줘요"다.
  - 초대 코드 만들기와 가족 관리(App-5-Family, FAM-9·12·14·16): #33
  - 반려동물 수정, 별로 보내기, 추가 등록(가족 탭): #33
  - 로그아웃할 때 마지막으로 본 가족 지우기: #34
  - 앱이 앞으로 올 때 내보내짐 안내 다시 확인, 보고 있던 가족이 404인 경우: #37
  - 실제 API(#44), 새 구성원 푸시(NOTI-5, #43)
  - Android 옮기기: #20
- 먼저 필요: #17

## 수용 기준
"저장 실패 다이얼로그"는 10-exceptions 7절의 `저장하지 못했어요` / `인터넷 연결을 확인하고 다시 시도해 주세요. 적은 내용은 그대로 있어요.`, 버튼 `닫기`·`다시 시도`다. 오프라인과 5xx에서 보인다. "이름 규칙"은 앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄인 값이 1자 이상 30자 이하(코드 포인트)이고 MEM-8의 문자만 쓰는 것이다(FAM-10, PET-8).

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 가족 시작 화면을 연다 | 마스코트, `함께 돌볼 가족을 만들어요`, 설명 두 줄, `새 가족 만들기`, `초대 코드로 참여하기`, 오른쪽 위 톱니바퀴가 있다 | FAM-19, B1, 10-exceptions 2절 |
| AC-2 | 가족 시작 화면에서 `새 가족 만들기`, `초대 코드로 참여하기`를 누른다 | 각각 가족 이름 화면, 초대 코드 화면으로 간다. 뒤로 가면 가족 시작 화면이다 | 04 6절 |
| AC-3 | 가족 이름 화면을 처음 연다 | 칸이 비어 있고, 아래에 회색 힌트 `한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요`와 `0/30`, 추천 칩 `콩이네`·`우리 가족`·`본가`가 있다. `가족 만들기`가 꺼져 있다 | FAM-10, B4 |
| AC-4 | 추천 칩을 누른다 | 칸에 칩의 글자가 들어간다 | B4 |
| AC-5 | 가족 이름에 MEM-8 밖의 문자가 있다 | 입력을 멈추고 0.4초 뒤 칸 아래에 `한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요`를 빨강으로 보여 준다 | FAM-10, MEM-8, 10-exceptions 0절·2절 |
| AC-6 | 가족 이름이 31자 이상이다 | 입력은 받고, 0.4초 뒤 `30자까지 쓸 수 있어요`를 보여 주고 글자 수를 빨강으로 보여 준다. 30자는 받는다 | FAM-10, 10-exceptions 2절 |
| AC-7 | 가족 이름이 비었거나 공백만 있다 | `가족 만들기`가 꺼져 있고 오류 문구는 없다. 이름 규칙에 맞으면 켜진다 | FAM-10, 10-exceptions 0절 |
| AC-8 | `가족 만들기`를 누른다 | 줄인 이름으로 가족을 만든다. 만든 회원이 가족장이다. 새 가족이 지금 가족이 되고 반려동물 등록 화면으로 간다 | FAM-8, FAM-10, `features/family.md` 가족을 만든다 |
| AC-9 | 가족을 만드는 요청이 끝나기 전에 `가족 만들기`를 다시 누른다 | 요청을 한 번만 보낸다 | 백엔드 spec 58 범위(같은 요청 두 번이면 가족 둘) |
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
| AC-34 | 시트에서 다른 가족을 누른다 | 시트가 닫히고 그 가족이 지금 가족이 된다. 마지막으로 본 가족으로 저장한다 | FAM-3, 05-prompts 3-iOS |
| AC-35 | 시트에서 `새 가족 만들기`, `코드로 참여`를 누른다 | 시트가 닫히고 각각 가족 이름 화면, 초대 코드 화면이 열린다. 첫 화면에서 뒤로 가면 오늘 화면이다. 끝까지 하면 AC-14·AC-17·AC-23·AC-28처럼 그 가족의 오늘 화면이다 | FAM-3, `features/family.md` 다른 가족으로 바꾼다 |
| AC-36 | 가족이 있는 회원이 앱을 연다 | 마지막으로 본 가족에 아직 속해 있으면 그 가족, 아니면 목록의 첫 가족의 오늘 화면을 연다 | 04 6절, 05-prompts 3-iOS |
| AC-37 | 지금 가족이 바뀐다(만들기, 참여, 이미 참여, 고르기, 앱 열기) | 그 가족 ID를 App Group `UserDefaults`에 저장한다 | 05-prompts 3-iOS, 04 11절, architecture.md 저장 |
| AC-38 | 초대 코드, 가족 이름, 반려동물 이름을 다룬다 | 로그에 남기지 않는다 | architecture.md 보안의 기본 |
| AC-39 | [화면] B1-FamilyStart, B4-FamilyName, B3-PetRegister, B2-JoinCode, B5-JoinConfirm, B6-Kicked, B7-FamilySwitch(시트 부분)를 화이트·다크·큰 글자로 본다 | 시안 PNG(`design/screens/`, `dark/`)와 같다. 큰 글자에서 글자가 잘리지 않고 화면이 스크롤된다 | B1~B7 |

## 데이터와 API
### ApiClient에 더하는 것
| 함수 | 결과 | 오류 |
|---|---|---|
| `createFamily(name:)` | `Family` | 400, 5xx |
| `checkInvite(code:)` | `InviteCheck(familyId, familyName, joined)` | 404, 403 `familyBanned`, 429 `inviteLimited(until:)`, 5xx |
| `joinFamily(familyId:code:)` | `Family` | 404, 403 `familyBanned`, 429 `inviteLimited(until:)`, 5xx |
| `registerPet(familyId:species:name:icon:)` | `Pet` | 400, 404, 409 `petNameDuplicated`, 5xx |
| `removalNotices()` | `[RemovalNotice(familyId, familyName)]` | 5xx |
| `confirmRemovalNotice(familyId:)` | 없음 | 404, 5xx |

- `ApiError`에 `familyBanned`(403 `FAMILY_BANNED`), `inviteLimited(until: Date)`(429 `FAMILY_INVITE_ATTEMPT_LIMITED`의 `blockedUntil`), `petNameDuplicated`(409 `PET_NAME_DUPLICATED`)를 더한다.
- `AppError`는 바꾸지 않는다. 화면이 따로 보여 주는 거절은 Repository가 결과 enum으로 돌려준다.

### 목
- 시드에 가족 둘을 더한다. `자취방`(태풍, 엄마. 가족장 엄마. 고양이 `나비` 하나. 만료된 코드 `OLD123`), `본가`(아빠 혼자. 가족장 아빠. 코드 `KG4A2P`). 콩이네의 코드는 그대로 `K7Q2MX`다. 태풍은 `본가`에 참여하지 않았다.
- `checkInvite`, `joinFamily`: 대소문자를 구분하지 않는다. 만료된 코드와 없는 코드는 404다. 회원별로 10분 안에 틀린 입력이 5번이면 429이고, 풀리는 시각은 다섯 번째의 10분 뒤다. 차단된 가족은 403이고 세지 않는다(백엔드 spec 63 AC-1·2·5·10).
- `createFamily`, `registerPet`: 이름 규칙을 어기면 400이다. `registerPet`은 같은 가족에 대소문자만 다른 같은 이름이 있으면 409다.
- 디버그용 `simulateRemoval(familyId:)`: 지금 회원을 그 가족에서 빼고 차단하고 안내를 남긴다.

### YakCore
| 타입 | 맡는 일 |
|---|---|
| `FamilySummary` | 가족, 구성원 수, 반려동물 수(별로 보낸 반려동물 뺌), 내가 가족장인지 |
| `LastFamilyStore` | 프로토콜: `load() async -> String?`, `save(_:) async`. `UserDefaultsLastFamilyStore`(App Group), 테스트용 `InMemoryLastFamilyStore` |
| `FamilyRepository` | `families()`, `summaries()`, `currentFamily()`(AC-36), `select(_:)`(AC-37), `create(name:)`, `checkInvite(code:) -> InviteCheckOutcome`, `join(_:code:) -> JoinOutcome`, `removalNotices()`, `confirmRemoval(_:)` |
| `InviteCheckOutcome`, `JoinOutcome` | `found`/`joined`, `alreadyJoined`, `invalidCode`, `banned`, `limited(until:)` |
| `PetRepository` | `register(familyId:species:name:icon:) -> PetRegisterOutcome`(`registered`, `duplicateName`) |
| `PetIcons` | 종류별 아이콘 코드: 강아지 `dog1`~`dog4`, 고양이 `cat1`~`cat4` |

## AI가 정한 것
- 가족 이름과 반려동물 이름은 닉네임과 같은 `NicknameRules`로 줄이고 검사한다. FAM-10과 PET-8이 MEM-7·MEM-8과 같은 규칙이다. 빈 이름의 문구는 10-exceptions 2절·3절에 없어, 빈 이름이면 버튼만 끈다.
- 404의 문구는 모두 `없는 코드예요. 다시 확인해 주세요`다. 백엔드 spec 61 AC-4가 없는 코드와 만료된 코드를 같은 404로 내려, 10-exceptions 2절의 `기간이 지난 코드예요…`를 고를 수 없다. 모음 티켓 #46에 적는다.
- 차단 문구는 위키 `features/family.md`의 `이 가족에 참여할 수 없어요. 가족장에게 확인해 주세요.`다. 10-exceptions 2절(`이 가족에는…`, 마침표 없음)과 다르고 위키를 따른다. 모음 티켓 #46에 적는다.
- 오류가 난 코드 칸은 비운다. 6칸이 찬 채로 남으면 다시 넣으려고 모두 지워야 하기 때문이다. 문구는 다음 입력까지 남긴다.
- 잠금은 앱이 저장하지 않는다. 다시 열고 입력하면 서버가 429로 다시 알려 준다(백엔드 spec 63 AC-5). 남은 시간은 주입한 시계(`AppClock`)로 센다.
- 가족을 만든 직후의 반려동물 등록 화면에는 뒤로 가기를 두지 않는다(밀기 제스처도 끈다). 백엔드 spec 58은 같은 요청 두 번을 막지 않아, 가족 이름 화면으로 돌아가 다시 누르면 가족이 둘 생긴다. B3 시안의 뒤로 가기는 가족 탭에서 반려동물을 더할 때(#33) 쓴다.
- 반려동물 등록 화면의 첫 종류는 `강아지`다. 종류 칸(Segmented)은 하나가 늘 골라져 있다. 아이콘은 MEM-11처럼 미리 고르지 않는다.
- 등록한 뒤에는 오늘 화면으로 간다. 두 번째 반려동물은 가족 탭(#33)에서 더한다.
- 추천 칩은 B4 시안의 `콩이네`, `우리 가족`, `본가`를 그대로 둔다. 기획과 문구 문서에 다른 값이 없다.
- 가족 시작 흐름(가족 시작 화면 뒤)과 B7에서 여는 흐름은 같은 경로 enum `FamilyRoute`(`familyName`, `joinCode`, `joinConfirm`)를 쓴다. B7에서는 전체 화면으로 덮어 연다. 반려동물 등록은 경로 밖(`AppFlow.petSetupFamily`)에 띄워 뒤로 갈 수 없다.
- 앱을 열 때의 순서: 토큰 확인(#17) → 내보내짐 안내 → 가족 목록 → 지금 가족. 안내를 불러오지 못하면 안내 없이 넘어간다. 다음에 열 때 다시 확인하기 때문이다.
- 가족 만들기, 반려동물 등록, 참여의 요청은 화면을 떠나도 끝까지 둔다. 서버에 생긴 가족과 반려동물을 앱이 놓치면 다시 만들어 둘이 되기 때문이다. 끝나면 그 결과로 간다. 만들기와 참여는 요청 중에 앱 바의 뒤로 가기를 끈다. 밀기 제스처는 살리고, 진행 중 표시를 `AppFlow`가 들어 밀어서 돌아간 뒤 새 화면에서 다시 눌러도 요청을 한 번만 보낸다. B7에서 덮어 연 흐름이 그새 닫혔으면 다시 열어 반려동물 등록을 보여 준다. 가족 고르기(B7, 이미 참여한 가족)는 저장한 뒤 화면을 떠났어도 그 가족으로 간다. 코드 확인의 결과와 참여의 거절은 화면을 떠나면 버린다.
- 내보내짐 화면은 마지막 안내를 확인한 뒤 갈 가족을 읽지 못하면 안내를 남겨 둔다. `다시 시도`는 확인부터 다시 한다(확인의 404는 성공으로 본다).
- B1 제목은 시안처럼 `함께 돌볼 가족을` / `만들어요` 두 줄로 나눈다. 문자열 값에 줄바꿈을 넣고 글자는 바꾸지 않는다.
- B1과 B6의 제목은 시안대로 큰 제목(26/800)이다. 14-components의 전체 화면 오류(22/800)와 다르다. 마스코트는 128이고 다크에서는 흰 테두리 그림이다. 모음 티켓 #46에 적는다.
- 지금 가족은 `AppFlow.currentFamily`가 들고, 오늘 화면의 가족 이름은 그 값을 쓴다.
- 마지막으로 본 가족의 키는 `lastFamilyId`이고 값은 가족 ID 하나다. 가족 이름은 저장하지 않는다.
- 디버그 빌드는 실행 인자로 시작 상태를 정한다: `-YakScreen familyStart|familyName|petRegister|joinCode|joinConfirm|kicked|familySwitch`, `-YakFillSample YES`(시안처럼 채움: 콩이네, 강아지 첫 아이콘과 콩이, 코드 `KG4A2`), `-YakMember sister`(목의 지금 회원), `-YakFail YES`(목의 요청이 모두 5xx로 실패. 저장 실패 다이얼로그를 찍을 때 씀). 릴리스 빌드에는 없다.
