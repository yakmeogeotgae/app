# 개발

spec, `docs/architecture.md`, 관련 ADR을 읽고 시작한다. 플랫폼 규칙(`ios/CLAUDE.md`, `.claude/rules/ios.md` 또는 `android/CLAUDE.md`, `.claude/rules/android.md`)은 그 폴더의 파일을 열면 자동으로 들어온다. 테스트는 `.claude/rules/testing.md`를 따른다.

## 로직 (모델, TimeRules, Josa, Repository, ViewModel)
TDD로 한다. spec의 수용 기준을 하나씩 끝까지 간다.

1. **실패:** 동작 하나의 테스트를 쓰고 실행해서 실패를 확인한다. 실패한 이유가 맞는지 본다.
2. **통과:** 통과할 만큼만 구현한다.
3. **정리:** 테스트가 통과하는 상태로 리팩터링한다.
4. 작업이 끝나면 테스트와 구현을 함께 로컬 커밋한다.

- 기대값은 spec의 수용 기준, 위키, 문구 문서에서 가져온다.
- 한 테스트만 빠르게 돌릴 때: iOS `xcodebuild test -only-testing:<타깃>/<테스트>`, Android `./gradlew :<모듈>:testDebugUnitTest --tests '<이름>'`

## 기기
- `.review/device.env`가 있으면 그 기기만 쓴다. 다른 시뮬레이터·에뮬레이터를 켜거나 끄지 않는다.
  - iOS: `xcrun simctl boot "$IOS_SIM_UDID"`, 설치 `xcrun simctl install "$IOS_SIM_UDID" <앱>`, 실행 `xcrun simctl launch "$IOS_SIM_UDID" <번들 ID> <인자>`
  - Android: `emulator -avd "$ANDROID_AVD" -port "$ANDROID_EMULATOR_PORT" -no-window -no-audio -read-only &` 뒤 `adb -s "$ANDROID_SERIAL" wait-for-device`, 설치 `./gradlew installDebug` (ANDROID_SERIAL을 따른다)
- AI는 Android 에뮬레이터를 스크린샷이나 화면 확인 직전에만 **반드시** 켜고, 끝나면 `adb -s "$ANDROID_SERIAL" emu kill`로 **반드시** 꺼야 한다. 빌드와 단위 테스트에는 켜지 않는다(메모리 약 8GB).
- 없으면 `docs/project.md`의 기본 기기를 쓴다.
- 작업이 끝나면 켠 기기를 끈다(`xcrun simctl shutdown`, `adb -s ... emu kill`).

## 외부 키
키가 없으면 `PLACEHOLDER_`로 시작하는 임시 값으로 진행하고 `docs/credentials.md`에 한 줄 더한다. 실제 값은 저장소에 넣지 않는다.

## 화면과 부품
1. `design/14-components.md`의 부품과 `design/screens/`의 PNG를 보고 만든다. 값은 토큰만 쓴다. DESIGN.md에 없는 값이 필요하면 가장 가까운 토큰을 쓰고 모음 티켓에 적는다.
2. 화이트·다크 프리뷰를 둔다.
3. 앱을 시뮬레이터(에뮬레이터)에서 그 화면까지 띄운다. 목 API와 디버그 시작 경로(갤러리, 디버그 메뉴, 실행 인자)를 써서 바로 그 상태로 연다.
4. 시안이 있는 화면만 `scripts/shot.sh <플랫폼> <화면 ID> light`로 화이트 한 번 찍는다.
5. 스크린샷과 시안을 함께 열어 눈에 띄는 차이만 고친다. 몇 pt 차이는 모음 티켓에 적는다.

## 검사
- 바뀐 앱만 `scripts/check.sh ios` 또는 `scripts/check.sh android`를 실행한다. 빌드와 단위 테스트만 돌고 화면 테스트는 main의 CI가 돌린다. 실패한 부분만 읽는다(로그는 `.review/logs/`).
- 포맷 오류는 `swiftformat ios`, `./gradlew ktlintFormat`으로 고친다.

## 멈추는 경우
| 상황 | 행동 |
|---|---|
| spec, ADR, 아키텍처를 바꿔야 함 | [documents.md](documents.md)로 돌아가 승인 ①을 다시 거침 |
| spec에 없는 것을 정해야 함 | 위키와 디자인을 보고 AI가 정함. spec의 "AI가 정한 것"에 적고 승인 ①을 다시 거침 |
| 같은 실패를 3번 고쳐도 해결 안 됨 | 시도한 것과 원인 추정을 티켓 댓글로 남기고 멈춤 |
| 통과하려면 검사나 테스트를 약하게 해야 함 | 원인을 가려 PR 본문에 적을 이유가 없으면 하지 않음 |

## 끝나는 조건
수용 기준을 모두 구현했고 바뀐 앱의 `scripts/check.sh`와 `scripts/check.sh lint`가 통과한다(lint는 수용 기준마다 테스트가 있는지도 본다). 그러면 [review.md](review.md)를 읽는다.
