# 프로젝트 설정

- 쓰는 사람은 이 파일에 값만 **반드시** 적어야 한다. 흐름과 규칙의 위치는 `docs/guide/`다.
- 빈 값이 필요해지면, AI는 값을 정하고 이 파일에 **반드시** 채워야 한다. 사람에게 묻는 값은 `docs/guide/collaboration.md`의 "사람에게 묻는 것"뿐이다.

## 기획
- 위치: `../wiki` (https://github.com/yakmeogeotgae/wiki)
- 읽는 법: 로컬 파일. 티켓을 시작할 때 `git -C ../wiki pull --ff-only`로 최신으로 만든다. `status: 확정`인 문서만 근거로 쓴다. 정책서(`policy/`)와 기능 명세(`features/`)가 다르면 정책서를 따른다.
- 참조 방식: 파일과 정책 번호, 이름 (예: `policy/dose.md` DOSE-5 놓침의 기준)
- 앱 명세: `docs/04-native-spec.md`, 단계: `docs/05-prompts.md`. 위키와 다르면 위키를 따른다.
- 디자인: `design/` (토큰 `DESIGN.md`, 부품 `14-components.md`, 문구 `10-exceptions-and-copy.md`, 모션 `12-motion-and-interactions.md`, 화면 `screens/`, `screens/dark/`)
- 원본 자료(`design/`, `dev-kit/`, `docs/04-native-spec.md`, `docs/05-prompts.md`)는 바꾸지 않는다. 어긋남은 모음 티켓에 적는다.

## 백엔드
- 저장소: https://github.com/yakmeogeotgae/backend (기본 브랜치 develop)
- API 계약: `shared/openapi.yaml`. 아직 없다. 생기기 전에는 백엔드의 `docs/domain/`과 `docs/spec/`을 참고하고 목 API를 쓴다.

## 티켓
- 도구: GitHub Issues (`yakmeogeotgae/app`). 에픽은 `epic` 라벨의 상위 이슈, 티켓은 그 하위 이슈다(모음 티켓은 에픽에 넣지 않는다).
- 조회·등록: `gh issue list`, `gh issue view`. 에픽은 `gh issue create --label epic`, 티켓은 `gh issue create --label ticket` 뒤 상위 이슈에 하위 이슈로 붙인다. 양식은 `.github/ISSUE_TEMPLATE/task.md`다.
- 플랫폼 라벨: `ios`, `android`, `both`
- 사람이 있어야 하는 티켓의 라벨: `needs-human` (유료 가입, 외부 배포)
- 진행 상태 라벨: `in-progress` (세션이 작업 중), `blocked` (멈춤. 티켓 댓글에 이유)
- 진행 현황: 고정 이슈 `docs: 진행 현황` (`dispatch` 스킬이 갱신)
- PR과 연결: PR 본문의 `Closes #{티켓 번호}`
- 완료 처리: 티켓은 PR이 병합되면 자동. 에픽은 하위 티켓이 모두 끝나면 AI가 닫는다.
- 모음 티켓: 제목이 `chore: 자잘한 정리 모음`인 열린 티켓 (둘 이상이면 번호가 가장 큰 것). 새로 만들 때는 `gh issue create --label ticket`

## 명령
- 전체 검사: `scripts/check.sh` (규칙 검사, 두 앱의 빌드와 테스트. 프로젝트가 없는 앱은 건너뛴다)
- 한 앱만: `scripts/check.sh ios`, `scripts/check.sh android`, 규칙 검사만: `scripts/check.sh lint`
- 포맷: `swiftformat ios` (iOS), `./gradlew ktlintFormat` (Android, `android/`에서)
- 스크린샷: `scripts/shot.sh <ios|android> <이름> <light|dark|large>` → `.review/shots/`
- iOS 시뮬레이터: `iPhone 17` (iOS 27.2). 없으면 `scripts/check.sh`가 가장 최신의 iPhone을 고른다.
- Android 에뮬레이터: `yak_pixel` (Pixel 9, Android 17, API 37). 켜기: `emulator -avd yak_pixel -port <포트> -no-window -no-audio -read-only &`
- 병렬 세션의 기기: `scripts/devices.sh <ios|android> <슬롯>` → `.review/device.env` (시뮬레이터 `yak-ios-1`, `yak-ios-2`)
- 외부 키와 계정: `docs/credentials.md`

## Git
- 원격: https://github.com/yakmeogeotgae/app (공개)
- 기본 브랜치: main
- 브랜치 이름: `종류/번호-요약` (예: `feat/12-ios-today-list`)
- 커밋·PR 제목: `종류: 요약 (#번호)` (예: `feat: iOS 오늘 목록 추가 (#12)`. 요약은 명사형)
- 종류: feat, fix, chore, docs, refactor, test, style, perf, ci, build, revert
- 병합 방식: Squash
- 병합하는 사람: AI (CI 통과와 승인 ② 뒤)
- PR 라벨: 제목의 종류와 같은 라벨 하나와 플랫폼 라벨 하나
- PR 담당자: PR을 만든 계정
- PR을 Draft로 만들기: 아니오

## 협업
- 승인 ①②: AI (사람이 2026-12-06에 위임)
- 사람의 역할: 문서를 읽고 의견을 낸다. 의견은 이슈나 PR 댓글로 남긴다.
- 일지 파일: `docs/journal/YYYY-MM-DD.md`
