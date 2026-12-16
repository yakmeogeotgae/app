# Spec: Android 모션 다듬기

- 상태: 승인
- 티켓: #40
- 관련: [iOS spec #38](38-ios-motion-polish.md), `design/12-motion-and-interactions.md`, `design/motion/M1~M13`

## 목표
iOS #38의 움직임을 Android에 같은 이름, 동작, 문구로 옮긴다.

## 범위
- 할 것: 아래 수용 기준
- 안 할 것: spec #38의 "안 할 것"과 같다.
- 먼저 필요: #38, #39

## 수용 기준
spec #38의 AC-1~AC-11을 Android에 그대로 적용한다. 번호와 근거도 같다. 플랫폼이 달라 다르게 적용하는 것은 아래뿐이다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 오늘, 기록, 가족 탭의 목록을 임계점 넘게 당김 | 마스코트가 흔들리고 light 햅틱이 한 번 울린다 | M10, 12-motion "햅틱 5종" |
| AC-10 | `animator_duration_scale`이 0이다 | 흔들림, 깜빡임, 체크 선, 글자 크기, 점이 움직이지 않는다 | 12-motion 0절, 티켓 |

## AI가 정한 것
- 당겨서 새로고침은 `PullToRefreshBox`의 제스처를 쓰고 표시는 마스코트를 직접 그린다.
- 새로고침의 상태(`MascotRefreshState`)는 화면 상태에 두고 뷰모델이 1초를 센다. 화면은 `Refresh` 액션만 보낸다.
- `animator_duration_scale`이 0이면 Compose가 페이드도 즉시 끝낸다. 앱은 배율을 무시하고 페이드를 억지로 틀지 않는다.
- 나머지는 spec #38의 "AI가 정한 것"과 같다. 임계점 햅틱만 앱이 직접 울린다(시스템이 울리지 않는다).
