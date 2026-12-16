# Spec: Android 잔소리

- 상태: 승인
- 티켓: #30
- 관련: `docs/spec/29-ios-nudge.md`, `docs/05-prompts.md` 6단계 Android, `policy/notification.md` NOTI-4·16·17·18, `design/10-exceptions-and-copy.md` 6절·7절, `design/12-motion-and-interactions.md` M6, 화면 C2-NudgeSheet

## 목표
Android 사용자가 iOS와 같은 잔소리 시트에서 가족에게 잔소리를 보낸다.

## 범위
- 할 것: #29 spec의 범위를 같은 이름, 필드, 동작, 문구로 Android에 옮긴다.
- 안 할 것: #29 spec의 "안 할 것"과 같다(직접 쓰기, H3, 알림 받기, 403·404·401 안내, 오프라인 띠).
- 먼저 필요: #29, #24

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | #29 spec의 AC-1~AC-14를 Android에서 확인한다 | 결과가 같다. 햅틱은 `rememberHaptic()`, 모션은 `Motion.kt`, 동작 줄이기는 Android의 애니메이션 배율 0이다 | #29 spec, architecture.md |
| AC-2 | [화면] C2-NudgeSheet를 화이트·다크·큰 글자로 본다 | 시안 PNG와 맞고(입력칸 제외), 큰 글자에서 글자가 잘리지 않고 보내기 버튼에 닿는다 | 티켓 완료 조건, D-163 |
| AC-3 | 시트가 열린 동안 뒤로 가기를 누른다 | 시트는 닫힌다 | CLAUDE.md 공통 규칙(플랫폼 기본) |

## 데이터와 API
#29 spec의 "데이터와 API"와 같다. `ApiClient.nudgeWaits`를 더하고, `nudge`는 돌려주는 값이 없으며, `NudgeResult`를 지운다. `MockScenario`에 `nudgeWaiting`을 더한다.

## AI가 정한 것
- #29 spec의 "AI가 정한 것"을 그대로 따른다.
