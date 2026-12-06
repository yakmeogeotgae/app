# 약먹었개 모션·인터랙션 명세 (v1 · 2026-12-04)

- 움직이는 시안: 캔버스의 **M 줄**(화이트·다크)에서 반복 재생돼요. 영상은 `motion/M*.mp4`(화이트)예요.
- 토큰과 규칙은 DESIGN.md를 따라요. 모션은 **순간에만** 써요: 완료, 충돌, 잔소리 전송, 놓침 전환.
- 문구는 10-exceptions-and-copy.md, 시간 규칙은 04-native-spec.md 7절이 기준이에요.

## 0. 공통 규칙

| 항목 | 값 |
|---|---|
| 성격 (2026-12-05 확정) | **또렷하게**: 매일 여러 번 보는 동작은 빠르고 단정하게. 보상 순간(발도장, 마지막 약 마스코트, 다 챙김)만 통통 튀게 |
| 기본 길이 | 누름 0.08초, 상태 바뀜 0.12~0.2초, 화면 요소 전환 0.25~0.35초, 보상 순간 0.5~0.8초 |
| 기본 곡선 | 들어올 때 `easeOutCubic`(cubic-bezier(.2,.8,.2,1)), 나갈 때 `easeIn` |
| 스프링 | 시트·토스트·당김 복귀: cubic-bezier(.2,1.15,.4,1) = 스프링 mass 1, stiffness 420, damping 30 (SwiftUI `Motion.spring`, Compose `Motion.springSpec()`) |
| 누름 | 누를 수 있는 모든 버튼·줄: 0.08초 동안 0.96배, 손을 떼면 0.15초에 1배 |
| 동작 줄이기 | iOS 동작 줄이기(`accessibilityReduceMotion`), Android 애니메이션 끄기(`rememberReduceMotion()`)가 켜지면 이동·크기·흔들림을 모두 0.15초 페이드로 바꿔요. 햅틱은 그대로 둬요 |
| 햅틱 | 아래 5종만 써요. 같은 순간에 두 번 울리지 않아요 |
| 금지 | 화면 전체가 튀는 효과, 색종이·반짝이, 반복되는 장식 애니메이션, 1초 넘는 대기 애니메이션 |

### 햅틱 5종

| 이름 | iOS (`Haptic.swift`) | Android (`Haptics.kt`) | 쓰는 곳 |
|---|---|---|---|
| success | `UINotificationFeedbackGenerator` `.success` | `CONFIRM` (API 30 미만 `VIRTUAL_KEY`) | 먹였어요, 다 챙김 |
| warning | `UINotificationFeedbackGenerator` `.warning` | `LONG_PRESS` | 동시 기록 충돌(409) |
| error | `UINotificationFeedbackGenerator` `.error` | `REJECT` (API 30 미만 `LONG_PRESS`) | 초대 코드 틀림, 잠김 |
| light | `UIImpactFeedbackGenerator(.light)` | `CONTEXT_CLICK` | 잔소리 보냄, 건너뛰기 확정, 당김 새로고침 임계점 |
| selection | `UISelectionFeedbackGenerator` | `CLOCK_TICK` | 스와이프 임계점, 피커·칩 바꾸기, 시트 끌어서 닫힘 임계점 |

## 1. 순간별 명세 (M 보드)

| 보드 | 순간 | 무엇이 움직이나 | 길이·곡선 | 햅틱 | 동작 줄이기 |
|---|---|---|---|---|---|
| M1-GiveTap | 먹였어요 누름 | ① 버튼 누름 0.96배 0.08초 ② 버튼 → `먹임` 배지 0.12초 ease-out(.3,0,0,1), 줄이 초록으로 한 번 옅게 반짝 ③ 체크 선 그리기 0.3초 ④ 머리 영역 `3/6 → 4/6` 숫자 바뀜과 진행바 0.5초 ease-out ⑤ 토스트 0.2초 스프링으로 올라옴, 아래 줄이 5초 동안 줄어듦(되돌리기 남은 시간) | 합계 약 0.8초 | success (체크 그릴 때) | 배지·숫자·토스트 페이드만 |
| M2-Undo | 토스트 되돌리기 | 줄 전체가 0.25초 크로스페이드로 먹였어요 버튼 상태로 돌아감. 진행바 되감김. 토스트가 `기록을 취소했어요`로 바뀜 | 0.25초 | 없음 | 그대로(이미 페이드) |
| M3b·M3c | 완료 효과 | 3장 참고 (평소 발도장, 마지막 약은 마스코트) | 0.5~0.6초 | success | 효과 없이 배지만 |
| M4-Conflict | 409 동시 기록 | 뒤 어둡게 0.2초 → 다이얼로그 0.2초 등장 후 좌우 흔들림 ±8px 3번, 0.3초 | 0.5초 | warning (흔들림 시작) | 흔들림 없이 페이드 |
| M5-SheetGesture | 줄 누름 → R0 시트, 끌어서 닫기 | 시트가 0.35초 스프링으로 올라옴. 손잡이·머리 영역을 끌면 손가락을 따라감. 높이의 30% 넘게 내리거나 빠르게 튕기면(속도 700px/s 이상) 0.2초 easeIn으로 닫힘, 아니면 스프링으로 복귀 | 열기 0.35 / 닫기 0.2 | 닫힘 임계점에서 selection | 페이드 0.15 |
| M6-NudgeSend | 잔소리 보내기 | 버튼 안 글자가 종이비행기로 바뀌어 오른쪽 위로 0.4초 날아감 → 시트 닫힘 0.2초 → 토스트 `○○에게 잔소리를 보냈어요` | 약 0.8초 | light (비행기 출발) | 비행기 없이 시트 닫힘 + 토스트 |
| M7-AllDone | 그날 마지막 약 기록 | 머리 영역 0.4초 크로스페이드: happy → sleep 마스코트, `다 챙겼어요`. 목록이 0.3초에 한 줄씩 접힘(다 챙긴 시각 접힘 규칙) | 약 0.8초 | success (한 번만, M1과 겹치면 M1 것만) | 크로스페이드만 |
| M8-BecomeMissed | 9:01 놓침 전환 | 앱이 열려 있을 때 경계 시각이 되면: 줄 배지 0.25초 크로스페이드 `기록 가능 → 놓침`, 위에 놓침 배너가 0.3초 내려옴(높이 펼침) | 0.3초 | 없음 (사용자가 일으킨 일이 아니라서) | 페이드 |
| M9-RowSwipe | 줄 왼쪽으로 밀기 (선택 기능) | 줄이 손가락을 따라가고 뒤에서 `건너뛰기`(skip) · `잔소리`(accent) 칸이 드러남. 칸 너비의 50% 넘으면 열린 채 멈춤, 아니면 복귀. 한 번에 한 줄만 열림 | 복귀 0.25 스프링 | 임계점에서 selection | 스와이프 없이 R0 시트만 |
| M10-PullRefresh | 당겨서 새로고침 | 목록이 최대 64px 내려옴. 마스코트가 나타나 좌우로 ±8° 흔들림(불러오는 동안). 끝나면 `방금 새로 불러왔어요` 1초 → 목록 스프링 복귀 | 복귀 0.3 | 임계점에서 light | 마스코트 흔들림 없이 표시 |
| M11-Skeleton | 처음 불러오기 | 0.3초 안에 오면 아무것도 안 보여 줌. 넘으면 뼈대(soft 면) 표시, 1.2초 주기로 옅어졌다 짙어짐. 내용이 오면 0.25초 페이드 | — | 없음 | 깜빡임 없이 정지 뼈대 |
| M12-CodeInput | 초대 코드 입력 | 한 칸 채울 때마다 글자가 0.12초 0.8→1배로 들어오고 테두리 accent. 6칸이 차면 자동 확인. 틀리면 칸 줄 전체 ±8px 흔들림 0.3초, 테두리 miss, 오류 문구 페이드. 0.6초 뒤 칸 비우고 첫 칸 포커스 | 0.3초 | error | 흔들림 없이 테두리·문구만 |
| M13-Splash | 앱 시작 | 마스코트 0.6→1.05→1배 팝 0.5초, 이름과 한 줄 소개 0.3초 페이드업, 점 세 개. 첫 데이터가 오면 바로 넘어감. 최대 1.2초 | 0.8초 | 없음 | 정지 화면 |

### 시트·다이얼로그·토스트 (모든 화면 공통)

| 요소 | 열기 | 닫기 |
|---|---|---|
| 바텀시트 | 0.35초 스프링, 뒤 overlay 0.2초 페이드 | 0.2초 easeIn, 끌어서 닫기(M5 기준) |
| 다이얼로그 | 0.2초 0.95→1배 + 페이드 | 0.15초 페이드. 바깥 누름으로 닫히지 않음(남에게 알림이 가는 확인이라서) |
| 토스트 | 아래에서 0.2초 스프링 | 3초 뒤(되돌리기 있으면 5초) 0.2초 페이드다운. 새 토스트가 오면 이전 것 바로 교체 |
| 배너(놓침·오프라인·밤 11시) | 0.3초 높이 펼침 | 0.2초 접힘 |
| 화면 이동 | 플랫폼 기본(iOS 밀기, Android 페이드스루) | 뒤로 가기 제스처 지원 |
| 탭 바꾸기 | 애니메이션 없음(바로 바뀜) | — |

## 2. 제스처

| 제스처 | 어디서 | 동작 |
|---|---|---|
| 누르기 | 먹였어요 버튼 | 확인 없이 바로 기록 (M1). 0.6초 안에 같은 버튼을 다시 눌러도 한 번만 보냄 |
| 누르기 | 복용 줄(버튼 밖) | R0 복용 메뉴 시트 (M5) |
| 길게 누르기 | 쓰지 않아요 | 숨은 기능을 만들지 않아요. 모든 행동은 R0 시트에서 보여요 |
| 아래로 끌기 | 시트 | 30% 넘거나 빠르게 튕기면 닫힘 (M5) |
| 당기기 | 오늘, 기록, 가족 목록 | 새로고침 (M10) |
| 왼쪽 밀기 | 오늘 복용 줄 | 선택 기능. 건너뛰기·잔소리 빠른 실행 (M9). 처음에는 끄고 출시 뒤 데이터 보고 켜도 돼요 |
| 가로 밀기 | 기록 탭 달력 | 이전·다음 달 |
| 뒤로 가기 | iOS 가장자리 밀기, Android 뒤로 | 입력 중이면 `작성 중인 내용이 사라져요` 다이얼로그 |

## 3. 먹였어요 완료 효과 (2026-12-05 확정)

| 언제 | 보드 | 모습 |
|---|---|---|
| 평소 | M3b-DonePaw | 체크가 그려지는 동시에 버튼 양옆에 코랄 발도장 두 개가 0.1초 차이로 찍히고 0.6초에 사라져요 |
| 그날 마지막 약 | M3c-DoneMascot → M7-AllDone | 마스코트가 버튼 위로 튀어나와 웃고 내려간 뒤, 머리 영역이 다 챙김으로 바뀌어요 |

- 발도장은 이 순간에만 써요. 아이콘이나 장식으로 쓰지 않아야 귀여움이 닳지 않아요.
- 햅틱 success는 한 번만 울려요. 마지막 약일 때도 M7에서 다시 울리지 않아요.
- 동작 줄이기가 켜지면 발도장과 마스코트를 빼고 배지 크로스페이드만 해요.
- M3a(체크 + 링)는 고르지 않은 안으로 남겨 둬요.

## 4. 구현 힌트 (SwiftUI · Compose)

- 공통 값은 `dev-kit/ios/DesignSystem/Motion.swift`, `dev-kit/android/designsystem/Motion.kt` 한곳에 있어요. 두 파일의 숫자는 같아요. 옛 Flutter 힌트는 `_archive/flutter/`에 있어요.

| 하는 일 | SwiftUI | Compose |
|---|---|---|
| 누름 0.96배 | `.buttonStyle(PressScaleStyle())` | `Modifier.pressScale(interactionSource)` + `indication = null` |
| 배지 바뀜 (M1) | `.contentTransition(.opacity)` + `withAnimation(Motion.swapCurve())` | `AnimatedContent(transitionSpec = fadeIn(Motion.swap()) togetherWith fadeOut(Motion.swap()))` |
| 체크 그리기 | `Path` + `.trim(from: 0, to: t)` | `Path` + `PathMeasure.getSegment(0, len * t)` |
| 숫자 바뀜 | `.contentTransition(.numericText())` + `.monospacedDigit()` | `AnimatedContent` (글자 `tnum`) |
| 진행바 | `withAnimation(Motion.enter(Motion.progress))`로 너비 | `animateFloatAsState(.., Motion.enter(Motion.PROGRESS))` |
| 흔들림 (M4, M12) | `.shake(trigger:)` | `Animatable(0f).animateTo(0f, Motion.shake)` → `Modifier.offset { }` |
| 시트 (M5) | `.sheet` + `.presentationDetents` + `.presentationCornerRadius(28)` | `ModalBottomSheet(shape = AppShapes.sheet, dragHandle = { 손잡이 })` |
| 토스트 | 맨 위 `overlay` + `.transition(.move(edge: .bottom).combined(with: .opacity))` + `Motion.spring` | `AnimatedVisibility(enter = slideInVertically + fadeIn)`, `Motion.springSpec()` |
| 발도장·마스코트 (M3b·M3c) | `.scaleEffect` + `.opacity`, `Motion.bouncy` | `graphicsLayer { scaleX; alpha }`, `Motion.bouncySpec()` |
| 다 챙김 (M7) | `.transition(.opacity)` 0.4초 | `Crossfade(animationSpec = tween(400))` |
| 당겨서 새로고침 (M10) | `.refreshable` (기본 모양 유지) | `PullToRefreshBox` 표시를 accent 색으로 |
| 밀기 (M9, 선택) | `.swipeActions` 또는 `DragGesture` | `SwipeToDismissBox` |
| 햅틱 | `Haptic.success.play()` 또는 `.sensoryFeedback(.success, trigger:)` | `rememberHaptic()(Haptic.Success)` |
| 동작 줄이기 | `@Environment(\.accessibilityReduceMotion)` → `Motion.resolve(_, reduceMotion:)` | `rememberReduceMotion()` → `Motion.resolve(spec, reduce)` |

- 낙관적 기록: M1은 누르자마자 화면을 바꾸고 요청을 보내요. 실패하면 0.25초 크로스페이드로 되돌리고 409면 M4, 그 밖에는 저장 실패 토스트.
- 느리게 보기: iOS 시뮬레이터 Debug › Slow Animations, Android 개발자 옵션 애니메이션 배율 5x.
- 동작 줄이기 확인: iOS 설정 › 손쉬운 사용 › 동작 › 동작 줄이기, Android `adb shell settings put global animator_duration_scale 0`.

## 5. 보드와 영상

| 보드 ID | 영상 |
|---|---|
| M1-GiveTap | motion/M1-GiveTap.mp4 |
| M2-Undo | motion/M2-Undo.mp4 |
| M3a-DoneCheck | motion/M3a-DoneCheck.mp4 |
| M3b-DonePaw | motion/M3b-DonePaw.mp4 |
| M3c-DoneMascot | motion/M3c-DoneMascot.mp4 |
| M4-Conflict | motion/M4-Conflict.mp4 |
| M5-SheetGesture | motion/M5-SheetGesture.mp4 |
| M6-NudgeSend | motion/M6-NudgeSend.mp4 |
| M7-AllDone | motion/M7-AllDone.mp4 |
| M8-BecomeMissed | motion/M8-BecomeMissed.mp4 |
| M9-RowSwipe | motion/M9-RowSwipe.mp4 |
| M10-PullRefresh | motion/M10-PullRefresh.mp4 |
| M11-Skeleton | motion/M11-Skeleton.mp4 |
| M12-CodeInput | motion/M12-CodeInput.mp4 |
| M13-Splash | motion/M13-Splash.mp4 |

- 영상 속 회색 동그라미는 손가락, 파란 칩은 햅틱이 울리는 시점, 아래 알약 글자는 단계 설명이에요. 앱에는 넣지 않아요.
- 보드는 `generator/motion.py`로 만들어요. 영상은 `generator/video.js`, 프레임 캡처는 `generator/frames.js`예요.
