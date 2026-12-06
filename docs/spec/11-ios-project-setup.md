# Spec: iOS 프로젝트, 토큰, 글꼴, 탭 뼈대

- 상태: 승인
- 티켓: #11
- 관련: `docs/05-prompts.md` 1-iOS, `docs/04-native-spec.md` 2~4절·6절·11절, `design/14-components.md` 8절 `AppTabBar`·12절, `design/12-motion-and-interactions.md` "탭 바꾸기", 화면 App-2-Home, ADR-0006, ADR-0007, ADR-0010

## 목표
iOS 앱을 XcodeGen 프로젝트와 로컬 패키지 YakKit으로 세우고, dev-kit의 토큰·그림·글꼴을 넣고, 직접 그린 하단 탭 4개의 뼈대를 띄운다. 다음 티켓이 화면과 부품을 이 위에 더한다.

## 범위
- 할 것:
  - `ios/project.yml`: 앱 타깃 `Yakmeogeotgae`(이름 약먹었개, iOS 17, Swift 6), 로컬 패키지 `YakKit`(`YakDesign`, `YakCore`), 테스트 스킴에 YakKit 테스트 포함
  - dev-kit 토큰 6개 → `YakDesign/Tokens/`, `Assets.xcassets`, Pretendard 4종(`UIAppFonts`), 앱 아이콘
  - 하단 탭 4개(오늘, 약, 기록, 가족)와 `AppTabBar`
  - `.swiftformat`, App Group과 Keychain 접근 그룹의 자리(이름과 entitlements), 릴리스 빌드의 임시 값 검사
- 안 할 것:
  - 공용 부품과 갤러리: #12
  - 탭 화면의 내용: 각 단계의 티켓. 이번에는 탭마다 `page` 바탕의 빈 화면이다.
  - 가족 탭의 설정 톱니, 오프라인 띠, 토스트: #34, #37
  - Kakao SDK, Firebase: #41, #43
  - 탭 안의 화면 이동(`NavigationStack`과 경로 enum): 첫 화면 이동이 생기는 티켓
- 먼저 필요: 없음

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 앱을 설치한다 | 홈 화면의 앱 이름은 `약먹었개`이고, 아이콘은 `design/icon/app-icon-ios-1024.png`다 | 05-prompts 1-iOS, 04 4절 앱 아이콘 |
| AC-2 | 앱을 실행한다 | 아래에 탭 4개가 왼쪽부터 오늘(clock), 약(pill), 기록(cal), 가족(users) 순서로 보이고 오늘이 켜져 있다 | 14-components 8절 AppTabBar, 04 6절 하단 탭 4개 |
| AC-3 | 꺼진 탭을 누른다 | 그 탭이 켜지고 그 탭의 화면이 애니메이션 없이 바로 보인다. 앞의 탭은 꺼진다 | 12-motion "탭 바꾸기" |
| AC-4 | 켜진 탭을 다시 누른다 | 켜진 탭과 화면이 그대로다 | 12-motion "탭 바꾸기" |
| AC-5 | VoiceOver로 탭 바를 읽는다 | 탭마다 이름(오늘, 약, 기록, 가족)을 읽고, 켜진 탭은 선택됨으로 읽는다. 탭마다 누를 곳은 44×44pt 이상이다 | `.claude/rules/ios.md` 접근성, 14-components 0절 누를 곳 |
| AC-6 | [화면] 탭 바를 화이트·다크·큰 글자로 본다 | App-2-Home(화이트, 다크)의 탭 바와 같다: 아이콘 23, 글자 11, 켜짐 accent·700, 꺼짐 hint, `tab` 바탕, 위 `line` 1. 큰 글자에서 탭 이름이 잘리지 않는다 | App-2-Home, dark/App-2-Home, 14-components 8절, ios/CLAUDE.md Dynamic Type |
| AC-7 | 앱이 글자를 그린다 | Pretendard Medium·SemiBold·Bold·ExtraBold가 앱에 등록되어 있다 | 04 4절 글꼴, 14-components 0절 |
| AC-8 | 공유 저장소의 이름을 읽는다 | YakCore가 Info.plist에서 App Group 이름과 Keychain 접근 그룹을 읽는다. 둘 중 하나라도 없거나 비었으면 읽기에 실패한다 | 04 11절 데이터 나눔, ADR-0010 |
| AC-9 | Release로 빌드한다 | `DEVELOPMENT_TEAM`이 비었거나 `PLACEHOLDER_`로 시작하면 빌드가 실패한다. Debug 빌드는 통과한다 | `docs/credentials.md` |
| AC-10 | [문서] 모듈을 본다 | `YakCore`는 SwiftUI와 UIKit을 가져오지 않고, `YakDesign`은 `YakCore`를 가져오지 않는다 | architecture.md 의존 방향, ADR-0006 |

## AI가 정한 것
- 번들 ID는 `app.yakmeogeotgae`다. Android 패키지(`docs/05-prompts.md` 1-Android)와 같게 했다.
- App Group은 `group.app.yakmeogeotgae`, Keychain 접근 그룹은 `$(AppIdentifierPrefix)app.yakmeogeotgae.shared`다. 위젯과 워치가 같은 이름을 쓴다. Team ID가 없어서 실제 기기에서는 아직 쓸 수 없다(`docs/credentials.md`).
- Team ID는 Git 밖의 `ios/Config/Secrets.xcconfig`에서 읽는다. 파일이 없으면 비어 있고, Debug 시뮬레이터 빌드는 서명 없이 돈다. 임시 값을 저장소에 두지 않으므로 `credentials.md`에 줄을 더하지 않는다.
- 탭 바는 `TabView`를 쓰지 않는다. `scripts/lint_ui.py`가 `TabView`를 막고, 14-components 12절의 "직접 그린 탭 바"만 지킨다. `RootView`는 켜진 탭의 화면 하나만 그린다. 네 화면을 겹쳐 두면 꺼진 화면도 접근성 트리에 남는다. 탭을 바꾸면 앞 화면의 상태는 남지 않고, 화면은 진입할 때 다시 불러온다(architecture.md "상태와 데이터 흐름").
- 탭 화면의 이름은 `TodayScreen`, `MedicationListScreen`, `HistoryScreen`, `FamilyScreen`이고, 폴더는 `Features/Today`, `Features/Medication`, `Features/History`, `Features/Family`다(04 3절). Android(#13)도 같은 이름을 쓴다.
- 탭은 enum `AppTab`(`today`, `medication`, `history`, `family`)이고, 탭 이름의 문구 키는 `tab_today`, `tab_medication`, `tab_history`, `tab_family`다. Android `strings.xml`도 같은 키를 쓴다.
- `AppTabBar`는 YakDesign에 두고 값(이름, 아이콘, 선택)만 받는다. `AppTab`은 앱 타깃에 둔다.
- 탭 바의 위아래 안쪽 여백은 DESIGN.md에 없어서 App-2-Home에 가장 가까운 간격 토큰을 쓴다.
- dev-kit에서 복사한 토큰 파일은 SwiftFormat 검사에서 뺀다. dev-kit과 견주기 쉽게 모양을 그대로 둔다. Swift 6로 빌드하려고 고친 곳은 PR 본문에 적는다.
