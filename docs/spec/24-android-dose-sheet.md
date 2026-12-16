# Spec: Android 복용 시트, 건너뛰기, 기록 취소, 동시 기록

- 상태: 승인
- 티켓: #24
- 관련: `docs/spec/22-ios-dose-sheet.md`, `docs/spec/23-android-today-list.md`, `docs/05-prompts.md` 4단계 Android, `policy/dose.md` DOSE-3·4·7·15, 화면 R0-DoseActions·R2-Skip·App-6-AlreadyGiven·App-6-AlreadySkipped

## 목표
Android 사용자가 iOS와 같은 복용 시트에서 먹였어요나 건너뛰기를 고르고, 자신이 남긴 기록을 취소한다. 다른 가족이 먼저 기록했으면 누가 먼저 했는지 안다.

## 범위
- 할 것: #22 spec의 범위를 같은 이름, 필드, 동작, 문구로 Android에 옮긴다.
- 안 할 것: #22 spec의 "안 할 것"과 같다(R1, R3, 잔소리 시트, 403·404·401 안내, 오프라인 띠).
- 먼저 필요: #22, #23

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | #22 spec의 AC-1~AC-24를 Android에서 확인한다 | 결과가 같다. 햅틱은 `rememberHaptic()`, 모션은 `Motion.kt`, 동작 줄이기는 Android의 애니메이션 배율 0이다 | #22 spec, architecture.md |
| AC-2 | [화면] R0-DoseActions, R2-Skip, App-6-AlreadyGiven, App-6-AlreadySkipped, 기록 시트, 취소 다이얼로그를 화이트·다크·큰 글자로 본다 | 시안 PNG와 맞고, 큰 글자에서 글자가 잘리지 않는다 | 티켓 완료 조건 |
| AC-3 | 시트나 다이얼로그가 열린 동안 뒤로 가기를 누른다 | 시트는 닫힌다. 다이얼로그는 `AppDialog`(#14)대로 닫히지 않는다 | CLAUDE.md 공통 규칙(플랫폼 기본) |

## 데이터와 API
`ApiClient`는 바꾸지 않는다. `TodayRepository`에 `skip`을 더하고, `MockScenario`에 `conflictGiven`·`conflictSkipped`를 더한다. `ModalBottomSheet` 대신 기존 `AppSheet` 부품을 쓴다.

## AI가 정한 것
- #22 spec의 "AI가 정한 것"을 그대로 따른다.
- 티켓 본문의 "ModalBottomSheet를 AppSheet 모양으로"는 #14에서 만든 `AppSheet`가 이미 그 모양이면 그대로 쓴다.
