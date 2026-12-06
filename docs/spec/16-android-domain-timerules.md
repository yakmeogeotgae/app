# Spec: Android 모델, TimeRules, Josa, 목 API

- 상태: 승인
- 티켓: #16
- 관련: iOS 짝 spec `docs/spec/15-ios-domain-timerules.md`, `docs/05-prompts.md` 2-Android, `docs/04-native-spec.md` 7절·9절·11절, `policy/dose.md` DOSE-3·4·5·7·8·12·13·14·15, `policy/notification.md` NOTI-4·16, `policy/prescription.md` RX-11·14·15·18·19, `policy/family.md` FAM-5·9·11, `policy/member.md` MEM-8·15, `policy/pet.md` PET-3·8, `design/10-exceptions-and-copy.md` 3절(조사), 화면 App-2-Home·D1-MedList(목 데이터), ADR-0006, ADR-0009

## 목표
iOS 짝 티켓(#15)의 YakCore를 Android의 `:core:domain`과 `:core:data`로 옮긴다. 두 앱의 모델 이름과 필드, 시간 판정, 조사, 목 API의 데이터와 거절 규칙은 같다.

## 범위
- 할 것:
  - `:core:domain`: 모델, `FamilyCalendar`, `TimeRules`, `Josa`, 서버 형식 JSON(`YakJSON`과 직렬화기)
  - `:core:data`: `ApiClient` 인터페이스, `ApiError`, `MockApiClient`, `MockData`(콩이네 시드)
  - `shared/time-rules-cases.json`의 모든 사례를 읽는 테스트. 사례 파일은 바꾸지 않는다.
- 안 할 것: iOS 짝 spec의 "안 할 것"과 같다. 더해서 아래를 하지 않는다.
  - Hilt로 `ApiClient`를 앱에 묶는 일: 화면 티켓에서 처음 쓸 때 한다. iOS도 이번 티켓에서 앱에 묶지 않았다.
- 먼저 필요: #13, #15

## 수용 기준
번호와 내용은 iOS 짝 spec과 같다. 근거도 같다.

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
| AC-11 | 목 API에서 가족, 구성원, 반려동물, 약, 처방, 오늘 복용을 읽는다 | 콩이네(가족장 태풍, 누나, 엄마, 아빠), 콩이(강아지)·보리(고양이)·별이 된 초코, 약 6개(그중 처방 없는 약 1개), 오늘 복용 6개다. 값은 iOS 짝 spec의 "목 데이터"와 같다 | App-2-Home, D1-MedList, 05-prompts 2-Android |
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
| AC-26 | [문서] 모듈을 본다 | `:core:domain`은 순수 Kotlin이고 Android와 Compose를 가져오지 않는다. `:core:data`는 Compose를 가져오지 않는다. TimeRules와 Josa는 현재 시각을 직접 읽지 않는다 | architecture.md 의존 방향·계층의 책임, ADR-0006 |

## 데이터와 API
모델, TimeRules의 함수, ApiClient의 함수와 오류, 목 데이터는 iOS 짝 spec의 "데이터와 API"와 이름, 필드, 결과가 같다. 아래는 플랫폼의 차이다.

| 항목 | iOS | Android |
|---|---|---|
| 일시 | `Date` | `java.time.Instant` |
| 날짜, 하루 중 시각 | YakCore의 `LocalDate`, `LocalTime` | `java.time.LocalDate`, `java.time.LocalTime` |
| 가족 시간대 | `FamilyCalendar.calendar` | `FamilyCalendar.zone`(`Asia/Seoul`)과 변환 함수 |
| 현재 시각 | `AppClock`(`SystemClock`, `FixedClock`) | `java.time.Clock`(`Clock.systemUTC()`, `Clock.fixed`) |
| 모델 | `struct`, `Codable` | `@Serializable data class` |
| `RepeatRule` | `enum`(연관 값) | `sealed interface`(`Daily`, `Weekdays`, `EveryNDays`, `MonthlyDay`), JSON의 `type`으로 나눔 |
| enum의 값 | `case given = "GIVEN"` | `GIVEN` (JSON 값과 같은 이름). `DoseRowTiming`은 `WAIT` … `CLOSED`이고 사례 파일의 `wait` … `closed`와 소문자로 맞춘다 |
| JSON | `YakJSON.makeDecoder()`, `makeEncoder()` | `YakJSON.json`(`kotlinx.serialization.json.Json`) |
| ApiClient | `protocol ApiClient: Sendable`, `async throws` | `interface ApiClient`, `suspend` 함수, 실패하면 `ApiError`를 던진다 |
| `ApiError` | `enum ApiError: Error` | `sealed class ApiError : Exception` (`BadRequest`, `Unauthorized`, `Forbidden`, `NotFound`, `Conflict(ApiConflict)`, `NudgeCooldown(waits)`, `Server`) |
| `MockApiClient` | `actor` | `Mutex`로 한 번에 한 요청만 바꾸는 `class` |
| 모듈 | YakCore 하나 | 모델·TimeRules·Josa·JSON은 `:core:domain`, ApiClient·ApiError·목은 `:core:data` |

## AI가 정한 것
- 일시와 날짜는 `java.time`을 쓴다. minSdk 26부터 쓸 수 있고, iOS가 직접 만든 `LocalDate`, `LocalTime`과 같은 뜻이다. 그래서 iOS의 `LocalDate`, `LocalTime`, `AppClock`을 따로 만들지 않는다.
- 현재 시각은 `java.time.Clock`으로 주입한다(`.claude/rules/android.md`, `.claude/rules/testing.md`). 목의 기본 시계는 `Clock.systemUTC()`다. 시간 판정은 늘 `FamilyCalendar.zone`으로 하므로 시계의 시간대는 결과를 바꾸지 않는다.
- `ApiError`, `ApiConflict`, `NudgeWait`, `NudgeResult`는 `:core:data`에 둔다. 티켓이 ApiClient를 `:core:data`에 두라고 정했고, 이 타입들은 ApiClient만 쓴다.
- `YakJSON`과 일시 직렬화기는 `:core:domain`에 둔다. 모델의 `@Serializable`이 직렬화기를 가리키기 때문이다. `:core:domain`은 `kotlinx-serialization-json`(순수 Kotlin)만 더 가져온다.
- JSON은 없는 선택 필드를 `null`로 읽고(`explicitNulls = false`), 모르는 키를 무시한다(`ignoreUnknownKeys = true`). iOS의 `JSONDecoder`가 하는 일과 같다. 쓸 때 `null`인 필드는 빼는데, iOS의 `JSONEncoder`도 `nil`을 빼므로 같다.
- 라이브러리를 더한다: `kotlinx-serialization-json` 1.13.0, `kotlinx-coroutines-core` 1.11.0, `kotlinx-coroutines-test` 1.11.0(테스트), Kotlin 직렬화 플러그인(Kotlin과 같은 버전). `android/CLAUDE.md`가 정한 라이브러리다. 버전은 2026-12-06의 Maven Central 최신 정식판이다.
- 사례 파일의 경로는 Gradle이 테스트에 시스템 속성(`timeRulesCases`)으로 넘긴다. 테스트의 작업 폴더에 기대지 않는다.
- iOS 짝 spec의 "AI가 정한 것"(목의 거절 규칙, `simulateRecord`, 시드는 만든 날 하루, 받침 규칙, 이름의 어긋남)은 Android에도 같다.
