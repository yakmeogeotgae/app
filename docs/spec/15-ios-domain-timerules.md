# Spec: iOS 모델, TimeRules, Josa, 목 API

- 상태: 승인
- 티켓: #15
- 관련: `docs/05-prompts.md` 2-iOS, `docs/04-native-spec.md` 7절·9절·11절, `policy/dose.md` DOSE-3·4·5·7·8·12·13·14·15, `policy/notification.md` NOTI-4·16, `policy/prescription.md` RX-11·14·15·18·19, `policy/family.md` FAM-5·9·11, `policy/member.md` MEM-8·15, `policy/pet.md` PET-3·8, `design/10-exceptions-and-copy.md` 3절(조사), 화면 App-2-Home·D1-MedList(목 데이터), 백엔드 `docs/domain/`, `docs/spec/10-api-common-response.md`, ADR-0006

## 목표
YakCore에 두 앱이 같이 쓸 모델, 시간 규칙, 조사 처리, ApiClient와 목 구현을 둔다. 다음 단계의 화면이 목 API로 시안과 같은 데이터를 그리고, 409·429·403을 재현한다.

## 범위
- 할 것:
  - 모델: `Member`, `Family`, `Pet`, `Medication`, `Prescription`(`RepeatRule`, `DoseTime`), `Dose`(`DoseRecord`), `Invite`, 날짜와 시각 값(`LocalDate`, `LocalTime`), 서버 시각 형식의 JSON 변환
  - `AppClock`(현재 시각 주입), `TimeRules`(04 7절 중 복용과 잔소리의 규칙, Asia/Seoul)
  - `Josa`
  - `ApiClient` 프로토콜, `ApiError`, `MockApiClient`(콩이네 시안 데이터)
  - `shared/time-rules-cases.json`에 사례 더하기(내일 새벽, 건너뛰기, 취소, 잔소리 대기, 경계 세 점)
- 안 할 것:
  - `LiveApiClient`, Repository, `AppError` 변환: 실제 연결과 화면 티켓. 이번 `ApiError`는 Repository가 나중에 `AppError`로 바꾼다.
  - 반복 일정으로 복용을 만드는 계산(RX-11), 처방 수정의 적용 시점(RX-14): 서버가 한다. 목은 오늘의 복용을 고정해 둔다. 그래서 목의 처방을 바꾸는 API는 없다.
  - 입력 길이 검사(건너뛰기 사유 200자 DOSE-15, 잔소리 문구 100자 NOTI-17): 화면 티켓이 입력에서 막는다. 목은 길이를 보지 않고 받는다.
  - 오늘 화면을 다시 불러오는 경계 시각과 `내일 새벽` 구역에 어느 복용을 넣는지(04 7절, DOSE-12 H5-LateNight): 4단계 오늘 화면 티켓
  - Android 옮기기: Android 짝 티켓
- 먼저 필요: #11

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 기록이 없는 복용의 예정 시각과 지금 시각으로 줄 상태, 기록 가능, 잔소리 가능, 상태를 판정한다 | `shared/time-rules-cases.json`의 `cases` 사례가 모두 맞는다. 예정 1시간 전부터 기록하고, 예정+1시간의 분이 끝나면 놓침이고, 예정한 날의 밤 12시가 되면 닫힌다 | DOSE-5, DOSE-12, DOSE-14, NOTI-4, 04 7절 |
| AC-2 | 밤 12시를 넘는 복용(00:30)을 전날 밤에 판정한다 | 전날 23:30부터 기록할 수 있고, 23:29:59에는 기록할 수 없다 | DOSE-12, `cases` |
| AC-3 | 실제 먹인 시각의 범위를 구한다 | 예정 1시간 전부터 지금까지다. `givenTimeRange` 사례가 모두 맞는다 | DOSE-13 |
| AC-4 | 기록을 취소한 시각으로 취소 뒤 상태를 구한다 | 예정+1시간의 분이 끝나기 전이면 아직 먹이지 않음, 그 뒤면 놓침이다. `afterCancel` 사례가 모두 맞는다 | DOSE-8 |
| AC-5 | 건너뛸 수 있는지 판정한다 | 예정한 날의 0시부터 밤 12시 전까지만 된다. 전날에는 안 된다. `skip` 사례가 모두 맞는다 | DOSE-15 |
| AC-6 | 기록을 취소할 수 있는지 판정한다 | 기록한 사람이 예정한 날의 밤 12시 전에만 된다. 다른 사람은 가족장이어도 안 된다. `cancel` 사례가 모두 맞는다 | DOSE-7 |
| AC-7 | 한 사람이 잔소리를 받을 수 있는지 판정한다 | 마지막으로 받은 때부터 10분이 되기 전에는 안 되고 남은 초를 알려 준다. 받은 적이 없으면 된다. `nudgeCooldown` 사례가 모두 맞는다 | NOTI-16 |
| AC-8 | 기기의 시간대가 서울이 아니다(예: 뉴욕) | TimeRules의 판정이 서울 시간대일 때와 같다 | 04 7절 시간대 |
| AC-9 | 이름 뒤에 조사를 붙인다 | 받침이 있으면 이/을/은/이에요, 없으면 가/를/는/예요다. 콩이가, 초코를, 보리는, 태풍이, 태풍을 | 10-exceptions 3절, 04 9절 |
| AC-10 | 영문이나 숫자로 끝나는 이름에 조사를 붙인다 | 끝 글자를 한국어로 읽은 받침을 따른다. `Mom`이, `Coco`가, `Mom2`가, `보리3`이 | MEM-8, PET-8 |
| AC-11 | 목 API에서 가족, 구성원, 반려동물, 약, 처방, 오늘 복용을 읽는다 | 콩이네(가족장 태풍, 누나, 엄마, 아빠), 콩이(강아지)·보리(고양이)·별이 된 초코, 약 6개(그중 처방 없는 약 1개), 오늘 복용 6개다. 값은 아래 "데이터와 API"와 같다 | App-2-Home, D1-MedList, 05-prompts 2-iOS |
| AC-12 | 목의 시계가 시안의 시각(12월 4일 오후 8:10)이다 | 오늘 복용 중 3개는 먹임, 귀약은 놓침, 오후 8시 심장약과 오후 10시 신장 영양제는 아직 먹이지 않음이다 | App-2-Home, DOSE-5 |
| AC-13 | 목에서 기록할 수 있는 복용을 먹였어요로 기록한다 | 상태가 먹임이 되고, 누른 사람은 지금 회원, 누른 시각은 지금이다. 실제 먹인 시각을 주면 그 값이 남는다 | DOSE-1, DOSE-2, DOSE-13 |
| AC-14 | 목에서 다른 구성원이 이미 먹였거나 건너뛴 복용을 기록하거나 건너뛴다 | 409 이미 기록됨으로 거절하고, 먼저 기록한 사람, 시각, 먹임인지 건너뜀인지를 준다. 복용은 바뀌지 않는다 | DOSE-3, DOSE-4, 04 9절 |
| AC-15 | 목에서 기록할 수 있는 때 밖의 복용을 기록하거나 건너뛰거나 취소한다 | 409 그사이 바뀜으로 거절한다 | DOSE-12, DOSE-14, DOSE-15, DOSE-7, 04 9절 |
| AC-16 | 목에서 실제 먹인 시각을 범위 밖(예정 1시간 전보다 앞, 지금보다 뒤)으로 준다 | 400으로 거절하고 복용은 바뀌지 않는다 | DOSE-13 |
| AC-17 | 목에서 내 기록을 취소한다 | 기록에 취소된 시각이 남고, 상태는 AC-4의 규칙을 따른다. 다시 기록하거나 건너뛸 수 있다 | DOSE-7, DOSE-8 |
| AC-18 | 목에서 다른 구성원의 기록을 취소한다 | 403으로 거절한다. 가족장도 같다 | DOSE-7 |
| AC-19 | 목에서 잔소리를 보낸다 | 나를 뺀 구성원에게 보낸다. 받는 사람 중 10분 안에 받은 사람은 빼고 남은 초와 함께 알려 준다. 모두 대기 중이면 429로 거절하고 받는 사람마다 남은 초를 준다 | NOTI-4, NOTI-16, 04 9절 |
| AC-20 | 목에서 예정 시각 전이거나 이미 먹였거나 건너뛴 복용에 잔소리를 보낸다 | 409 그사이 바뀜으로 거절한다 | NOTI-4 |
| AC-21 | 목에서 받는 사람에 나를 넣는다 | 400으로 거절한다 | NOTI-4 |
| AC-22 | 목에서 가족장이 아닌 회원이 약을 삭제한다 | 403으로 거절한다 | RX-18, FAM-9 |
| AC-23 | 목에서 가족장이 처방한 적이 없는 약을 삭제한다 / 처방한 적이 있는 약을 삭제한다 | 앞의 것은 목록에서 빠진다. 뒤의 것은 409 그사이 바뀜으로 거절한다 | RX-19 |
| AC-24 | 목에서 없는 ID를 부른다 | 404로 거절한다 | 04 9절 |
| AC-25 | 서버 형식의 JSON(`2026-12-04T20:00:00`, 오프셋 없음)을 모델로 읽고 다시 쓴다 | 서울 시각으로 읽고 같은 문자열로 쓴다. 날짜는 `2026-12-04`, 하루 중 시각은 `20:00`이다 | 백엔드 spec 10 AC-14·15 |
| AC-26 | [문서] 모듈을 본다 | YakCore는 Foundation만 가져온다. TimeRules와 Josa는 현재 시각을 직접 읽지 않는다 | architecture.md 의존 방향·계층의 책임, ADR-0006 |

## 데이터와 API
### 모델 (`YakCore/Model`)
| 모델 | 필드 |
|---|---|
| `Member` | `id`, `nickname: String?`, `icon: String?`. 탈퇴한 회원은 둘 다 없다(MEM-15). `isWithdrawn` |
| `Family` | `id`, `name`, `leaderId`, `members: [Member]` |
| `Pet` | `id`, `familyId`, `species: PetSpecies`(`DOG`, `CAT`), `name`, `icon: String`, `starredAt: Date?` |
| `Medication` | `id`, `familyId`, `name`, `unit: DoseUnit`(RX-15의 9개), `memo: String?` |
| `Prescription` | `id`, `petId`, `medicationId`, `repeat: RepeatRule`, `times: [DoseTime]`, `startDate: LocalDate`, `endDate: LocalDate?`, `endedAt: Date?` |
| `RepeatRule` | `daily`, `weekdays([Weekday])`, `everyNDays(Int)`, `monthlyDay(Int)` (RX-11). JSON `{"type": "DAILY"|"WEEKDAYS"|"EVERY_N_DAYS"|"MONTHLY_DAY", "weekdays"?, "intervalDays"?, "dayOfMonth"?}` |
| `DoseTime` | `time: LocalTime`, `amount: Double` |
| `Dose` | `id`, `prescriptionId`, `petId`, `medicationId`, `scheduledAt: Date`, `amount: Double`, `status: DoseStatus`(`PENDING`, `GIVEN`, `SKIPPED`, `MISSED`), `recordedBy: String?`, `recordedAt: Date?`, `givenAt: Date?`, `skipReason: String?`, `history: [DoseRecord]` |
| `DoseRecord` | `kind: DoseRecordKind`(`GIVEN`, `SKIPPED`), `memberId`, `recordedAt`, `givenAt: Date?`, `skipReason: String?`, `canceledAt: Date?` |
| `Invite` | `code`, `expiresAt` |

### TimeRules (`YakCore/TimeRules.swift`)
모든 함수는 예정 시각과 지금 시각을 받는 순수 함수다. 하루는 서울 시간대의 0시부터 다음 날 0시 전까지다.

| 함수 | 결과 |
|---|---|
| `rowTiming(scheduledAt:now:)` | `DoseRowTiming`: `wait`, `ready`, `due`, `miss`, `closed` (기록이 없는 복용) |
| `canRecord(scheduledAt:now:)` | 예정−1시간 ≤ 지금 < 예정한 날의 밤 12시 |
| `canNudge(scheduledAt:now:)` | 예정 ≤ 지금 < 예정한 날의 밤 12시 |
| `unrecordedStatus(scheduledAt:now:)` | 지금 ≥ 예정+1시간+1분이면 `MISSED`, 아니면 `PENDING` |
| `statusAfterCancel(scheduledAt:canceledAt:)` | `unrecordedStatus`와 같은 규칙 |
| `givenTimeRange(scheduledAt:now:)` | 예정−1시간 ... 지금 |
| `canSkip(scheduledAt:now:)` | 예정한 날의 0시 ≤ 지금 < 예정한 날의 밤 12시 |
| `canCancel(scheduledAt:now:isRecorder:)` | 기록한 사람이고 지금 < 예정한 날의 밤 12시 |
| `nudgeWaitSeconds(lastReceivedAt:now:)` | 마지막으로 받은 때+600초 − 지금을 올림한 초. 0 이하면 0 |

### ApiClient (`YakCore/API`)
| 함수 | 결과 | 오류 |
|---|---|---|
| `me()` | `Member` | |
| `families()` | `[Family]` | |
| `pets(familyId:)` | `[Pet]` (별이 된 반려동물 포함) | 404 |
| `medications(familyId:)` | `[Medication]` | 404 |
| `prescriptions(familyId:)` | `[Prescription]` | 404 |
| `doses(familyId:date:)` | 그날의 `[Dose]` | 404 |
| `invite(familyId:)` | `Invite?` | 404 |
| `give(doseId:givenAt:)` | `Dose` | 409 이미 기록됨, 409 그사이 바뀜, 400, 404 |
| `skip(doseId:reason:)` | `Dose` | 409 이미 기록됨, 409 그사이 바뀜, 404 |
| `cancelRecord(doseId:)` | `Dose` | 403, 409 그사이 바뀜, 404 |
| `nudge(doseId:recipientIds:message:)` | `NudgeResult(sentTo: [String], waiting: [NudgeWait])` | 429, 409 그사이 바뀜, 400, 404 |
| `deleteMedication(medicationId:)` | 없음 | 403, 409 그사이 바뀜, 404 |

`ApiError`: `badRequest`, `unauthorized`, `forbidden`, `notFound`, `conflict(ApiConflict)`, `nudgeCooldown([NudgeWait])`, `server`. `ApiConflict`: `alreadyRecorded(DoseRecord)`, `stale`. `NudgeWait`: `memberId`, `remainingSeconds`.

### 목 데이터 (`MockApiClient`, 오늘은 목 시계의 서울 날짜)
- 지금 회원: 기본은 태풍. 다른 회원으로 만들 수 있다.
- 가족 `콩이네`: 태풍(가족장, `sun`), 누나(`flower`), 엄마(`heart`), 아빠(`leaf`)
- 반려동물: 콩이(`DOG`, `dog1`), 보리(`CAT`, `cat1`), 초코(`DOG`, `dog2`, 별이 됨)
- 약과 처방 (D1-MedList)

  | 약 | 단위 | 처방 |
  |---|---|---|
  | 심장약 | 정 | 콩이, 매일 08:00·20:00, 0.5 |
  | 관절 영양제 | 개 | 콩이, 매일 13:00, 1 |
  | 신장 영양제 | ml | 콩이, 매일 22:00, 2 |
  | 눈약 | 방울 | 보리, 매일 08:00, 1 |
  | 귀약 | 방울 | 보리, 2일마다 19:00, 3, 끝나는 날 오늘+6일 |
  | 아포퀠 5.4mg | 정 | 없음 |

- 오늘 복용 (App-2-Home): 심장약 08:00 콩이(엄마가 08:03에 먹임), 눈약 08:00 보리(엄마가 08:04에 먹임), 관절 영양제 13:00 콩이(누나가 13:10에 먹임), 귀약 19:00 보리, 심장약 20:00 콩이, 신장 영양제 22:00 콩이. 기록이 없는 복용의 상태는 `TimeRules.unrecordedStatus`로 정한다.
- 초대 코드: `K7Q2MX`, 만료는 지금+18시간

## AI가 정한 것
- 모델 이름은 05-prompts 2-iOS를 따라 `Medication`, `species`로 한다. 백엔드 도메인은 `Medicine`, `PetType`이라 다르다. `shared/openapi.yaml`이 생기면 그 이름으로 맞춘다. 어긋남은 모음 티켓 #46에 적는다.
- 아이콘은 YakCore에서 문자열(`dog1`, `sun`)로 둔다. YakCore는 YakDesign의 `PetIcon`, `MemberIcon`을 가져오지 못한다(architecture.md 의존 방향). 화면이 `PetIcon(rawValue:)`로 바꾼다.
- 양은 `Double`이다. 두 앱이 같은 타입을 쓰고, RX-15의 양은 0.5 같은 짧은 소수다.
- 현재 시각은 `AppClock` 프로토콜(`now: Date`)로 주입한다. 이름이 Swift 표준의 `Clock`과 겹치지 않게 했다. 구현은 `SystemClock`, `FixedClock`이다.
- 23:30 사례가 자정에 `closed`, `MISSED`인 것은 DOSE-14의 경계(밤 11시부터의 복용은 놓침 전에 마감)로 확인했다. 사례의 `note`를 이 근거로 고친다.
- 영문 끝 글자의 받침은 알파벳 이름의 한국어 읽기를 따른다. L(엘), M(엠), N(엔), R(알)만 받침이 있다. 숫자는 한국어 읽기(0 영, 1 일, 3 삼, 6 육, 7 칠, 8 팔은 받침 있음)를 따른다. MEM-8이 한글, 영문, 숫자만 받으므로 그 밖의 글자는 받침이 없다고 본다.
- 목의 거절 규칙: 시간 밖이거나 상태가 맞지 않는 요청은 `409 그사이 바뀜`이다. 화면은 이것을 받으면 새로 불러온다(04 9절). 처방한 적이 있는 약의 삭제도 같다. 화면은 그런 약의 삭제를 미리 막으므로 이 응답은 그사이 누가 처방했을 때다.
- 목은 받는 사람이 비었거나, 나나 가족이 아닌 사람이 있거나, 같은 사람이 두 번 있으면 400이다(NOTI-4 "나를 뺀 구성원 중에서 고른다").
- 모두 대기 중일 때만 429다. 일부만 대기 중이면 성공으로 보내고 `waiting`에 남은 초를 준다(H3-NudgeCooldown, NOTI-16).
- 목에는 다른 구성원이 같은 복용을 먼저 기록하는 일을 흉내 내는 `simulateRecord(doseId:by:kind:)`를 둔다. 동시 기록(DOSE-3)을 테스트와 디버그 화면에서 재현한다. 이미 기록이 있는 복용에는 409 이미 기록됨이다(R-MED-11).
- 목의 시드는 만들 때의 오늘 하루만 있다. 자정을 넘기면 새 날의 복용은 없다. 4단계 오늘 화면 티켓이 경계 시각에 다시 불러오는 동작을 만들 때 목을 다시 만든다.
- 목의 기본 시계는 기기 시계다. 시안의 상태를 재현할 때는 `FixedClock`(2026-12-04 20:10 서울)을 넘긴다.
- 서버 시각 형식은 백엔드 spec 10의 AC-14·15를 따라 오프셋 없는 `yyyy-MM-dd'T'HH:mm:ss`를 서울 시각으로 읽고 쓴다. `YakJSON.makeDecoder()`, `YakJSON.makeEncoder()`가 만든다. `JSONDecoder`가 `Sendable`이 아니라 전역 값 대신 만드는 함수로 둔다.
