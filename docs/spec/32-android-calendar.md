# Spec: Android 기록 달력

- 상태: 승인
- 티켓: #32
- 관련: `docs/spec/31-ios-calendar.md`, `docs/05-prompts.md` 7단계 Android, `policy/dose.md` DOSE-5·6·9·10, `policy/pet.md` PET-10, 위키 `features/dose.md`, `design/10-exceptions-and-copy.md` 8절, `design/12-motion-and-interactions.md` 2절, 화면 App-4-History·App-4-HistoryPet

## 목표
Android 사용자가 iOS와 같은 기록 탭에서 날짜마다 놓침·완료를 보고, 고른 날의 복용 기록을 본다.

## 범위
- 할 것: #31 spec의 범위를 같은 이름, 필드, 동작, 문구로 Android에 옮긴다. 달력은 `LazyVerticalGrid`로 직접 그린다.
- 안 할 것: #31 spec의 "안 할 것"과 같다(복용 상세와 취소 흔적, 기록 탭에서의 기록, 403·404·401 안내, 오프라인 띠).
- 먼저 필요: #31, #24

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | #31 spec의 AC-1~AC-16을 Android에서 확인한다 | 결과가 같다. 햅틱은 `rememberHaptic()`이고, "앱이 앞으로 옴"은 `ON_START`다 | #31 spec, architecture.md |
| AC-2 | [화면] App-4-History, App-4-HistoryPet을 화이트·다크·큰 글자로 본다 | 시안 PNG와 맞고(다른 곳은 #31 spec의 "AI가 정한 것"뿐), 큰 글자에서 잘리지 않는다 | 티켓 완료 조건 |

## 데이터와 API
#31 spec의 "데이터와 API"와 같다. `YearMonth`는 `java.time.YearMonth`를 쓴다. `DoseDayMark`·`DoseMark`는 `:core:domain`에, `HistoryRepository`·`HistorySnapshot`은 `:core:data`에 둔다.

## AI가 정한 것
- #31 spec의 "AI가 정한 것"을 그대로 따른다.
- `LazyVerticalGrid`는 세로 스크롤 안에 넣지 못하므로 기록 화면 전체가 7칸 격자 하나다. 칩, 카드, 목록은 한 줄을 모두 차지한다.
- 디버그 시작 화면은 `yakScreen history`, `historyPet`이다. iOS `-YakScreen`의 이름과 같다.
