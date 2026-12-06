@AGENTS.md
@docs/project.md
@docs/guide/collaboration.md

# 약먹었개 (iOS·Android 네이티브 앱)

가족이 함께 쓰는 반려동물 투약 앱이에요. iOS는 Swift + SwiftUI(`ios/`), Android는 Kotlin + Jetpack Compose(`android/`)예요.

- **규칙의 원천**: 위키 정책서 https://yakmeogeotgae.github.io/wiki/
- **명세**: docs/04-native-spec.md, 단계별 할 일: docs/05-prompts.md
- **예외와 문구**: design/10-exceptions-and-copy.md
- **토큰**: design/DESIGN.md, **부품과 이름표**: design/14-components.md (12절)
- **화면**: design/screens/ (다크는 design/screens/dark/), **모션**: design/12-motion-and-interactions.md, 영상 design/motion/
- **두 앱이 함께 쓰는 것**: shared/openapi.yaml(API 계약), shared/time-rules-cases.json(시간 규칙 사례)
- 플랫폼별 규칙은 ios/CLAUDE.md, android/CLAUDE.md

## 공통 규칙
- 두 앱은 화면 모양과 동작이 똑같아야 한다. 다른 것은 플랫폼 기본(뒤로 가기, 공유, 권한 창)뿐이다.
- 화면, 뷰모델, 부품, 모델의 이름과 필드 이름을 두 앱에서 똑같이 맞춘다(14-components.md 12절).
- 정책이 헷갈리면 추측하지 말고 위키의 정책 ID를 찾아 따른다. 명세와 위키가 다르면 위키가 이긴다.
- 앱 안 문구는 종 중립("반려동물")이고 해요체다.
  - 이모지는 UI에 쓰지 않는다.
  - 문구는 10-exceptions-and-copy.md에 있는 것을 그대로 쓴다.
- 색, 글자, 간격, 모서리, 모션 값은 디자인 시스템 토큰만 쓴다. 화면에 숫자나 색 값을 직접 쓰지 않는다. DESIGN.md에 없는 값이 필요하면 먼저 묻는다.
- Material이나 iOS 기본 모양이 그대로 나오면 디자인과 다른 것이다. 부품은 14-components.md대로 직접 그린다.
- 모션 길이·곡선·햅틱은 Motion·Haptic 파일 한곳에 두고, 동작 줄이기가 켜지면 페이드로 바꾼다.
- 시간 판정(기록 가능, 놓침, 마감, 취소, 잔소리)은 TimeRules 한곳에서만 한다. 테스트는 shared/time-rules-cases.json을 읽어서 돌린다.
- 서버 상태가 진실의 원천이다.
  - 탭하면 즉시 반영하고, 실패하거나 충돌하면 서버 값으로 되돌린다.
  - 오프라인 기록은 쌓아 두지 않는다.
- 가족장만 하는 일(FAM-9, PET-5, RX-18)은 가족장이 아닌 사람에게 버튼을 보여 주지 않는다.
- 백엔드가 준비되기 전에는 MockApiClient를 쓴다. ApiClient 인터페이스 뒤에서 바꿔 끼울 수 있게 한다.
- 모델·API·TimeRules·Josa는 UI 없는 모듈(iOS YakCore, Android core:domain·core:data)에 둔다. 나중에 위젯과 워치가 쓴다.
- 작업은 05-prompts.md 단계대로 한다. 단계마다 iOS를 먼저 끝내고 같은 단계를 Android로 옮긴다. 시키지 않은 다음 단계로 넘어가지 않는다.
- 화면을 만들면 시뮬레이터·에뮬레이터 스크린샷을 찍어 design/screens/의 같은 ID PNG와 비교하고, 다른 곳을 고친다.

## 개발 흐름
흐름과 승인의 기준은 `docs/guide/flow.md`, 리뷰는 `docs/guide/review.md`에 있다. 승인 ①②와 병합은 AI가 한다(ADR-0013).

- AI는 티켓 작업을 `/next`로 **반드시** 시작해야 한다. 05-prompts.md의 단계는 GitHub의 에픽과 티켓으로 나뉘어 있다.
- 지금 폴더가 이미 시작한 티켓의 워크트리이면, AI는 `work` 스킬로 **이어서 할 수 있다**.
- AI는 티켓을 진행할 때 `work` 스킬을 **반드시** 따라야 한다.
- AI는 코드를 쓰기 전에 `docs/architecture.md`를 **반드시** 읽어야 한다.
- 사람이 "끝까지 계속"이나 "알아서 다 해"라고 하면, AI는 `/loop /dispatch`로 티켓을 병렬로 **반드시** 진행해야 한다. 아니면 티켓 하나를 병합하고 멈춘다.

## 읽기
대화에 한 번 들어온 내용은 그 뒤의 모든 요청에 실린다.

- AI는 파일을 Read 도구로 **반드시** 읽어야 한다. Bash로 읽은 규칙 파일(`.claude/rules/`)은 자동으로 들어오는 규칙과 겹쳐 두 번 실린다.
- 파일 여럿을 읽으면, AI는 한 턴에 Read 여러 개로 **반드시** 읽어야 한다.
- AI는 이미 대화에 들어와 있는 규칙 파일과 `@`로 불러온 파일을 **절대** 다시 읽어서는 안 된다.
- AI는 명령의 출력에서 필요한 부분만 **반드시** 받아야 한다. 빌드 출력은 `scripts/check.sh`가 실패한 부분만 보인다. diff는 `git diff --stat`을 먼저 본다.
- 화면 PNG는 비교할 것만 연다. 그림 하나가 수천 토큰이다.
