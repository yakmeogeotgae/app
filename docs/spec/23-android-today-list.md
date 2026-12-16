# Spec: Android 오늘 목록과 먹였어요

- 상태: 승인
- 티켓: #23
- 관련: `docs/spec/21-ios-today-list.md`, `docs/05-prompts.md` 4단계 Android, `policy/dose.md` DOSE-5, 7, 8, 12, 14, 화면 App-2-Home·C1-HomeMissed·H5-LateNight·H2-DoseDone·H4-AllDone

## 목표
Android 사용자가 iOS와 같은 오늘 화면에서 약을 보고 먹였어요를 눌러 기록한다.

## 범위
- 할 것: #21 spec의 범위를 같은 이름, 필드, 동작, 문구로 Android에 옮긴다.
- 안 할 것: #21 spec의 "안 할 것"과 같다. #22(시트, 다이얼로그)의 Android 작업은 그 짝 티켓이 맡는다.
- 먼저 필요: #21, #20

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | #21 spec의 AC-1~AC-30을 Android에서 확인한다 | 결과가 같다. `AppClock`은 `java.time.Clock`, `scenePhase` active는 `ON_START`, `Motion`·햅틱은 `Motion.kt`·`rememberHaptic()`이다 | #21 spec, architecture.md |
| AC-2 | [화면] 티켓의 화면 5개를 화이트·다크·큰 글자로 본다 | 시안 PNG와 맞고, 큰 글자에서 글자가 잘리지 않는다 | 티켓 완료 조건 |

## 데이터와 API
`ApiClient`는 바꾸지 않는다. `core:domain`과 `core:data`에 #21 spec "YakCore" 표와 "목" 절의 타입과 동작을 같은 이름으로 더한다. 디버그 실행 인자는 기존 Android 방식(`LaunchOptions`)으로 `YakScenario`, `YakNow`를 받는다.

## AI가 정한 것
- #21 spec의 "AI가 정한 것"을 그대로 따른다.
