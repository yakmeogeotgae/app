# Spec: Android 프로젝트, 토큰, 글꼴, 탭 뼈대

- 상태: 승인
- 티켓: #13
- 관련: iOS 짝 `docs/spec/11-ios-project-setup.md`, `docs/05-prompts.md` 1-Android, `docs/04-native-spec.md` 2~4절·6절·11절, `design/14-components.md` 8절 `AppTabBar`·12절, `design/12-motion-and-interactions.md` "탭 바꾸기", 화면 App-2-Home, ADR-0004, ADR-0006, ADR-0007, ADR-0009, ADR-0010

## 목표
Android 앱을 Gradle 모듈 4개로 세우고, dev-kit의 토큰·그림·글꼴을 넣고, 직접 그린 하단 탭 4개의 뼈대를 띄운다. iOS(#11)와 같은 이름, 같은 동작이다. 다음 티켓이 화면과 부품을 이 위에 더한다.

## 범위
- 할 것:
  - Gradle Kotlin DSL 프로젝트: `:app`, `:core:designsystem`, `:core:domain`(순수 Kotlin), `:core:data`. 패키지 `app.yakmeogeotgae`. 버전 카탈로그, Hilt, ktlint 플러그인(`ktlintCheck`), minSdk 26
  - dev-kit 토큰 7개 → `core/designsystem`, `res/drawable`, Pretendard 4종(`res/font`, 소문자 이름), 적응형 앱 아이콘
  - 하단 탭 4개(오늘, 약, 기록, 가족)와 `AppTabBar`, edge-to-edge
- 안 할 것:
  - 공용 부품과 갤러리: #14
  - 탭 화면의 내용: 각 단계의 티켓. 이번에는 탭마다 `page` 바탕의 빈 화면이다.
  - 가족 탭의 설정 톱니, 오프라인 띠, 토스트: 해당 단계의 티켓
  - Kakao SDK, Firebase, Retrofit, DataStore: 쓰는 티켓에서 더한다.
  - 탭 안의 화면 이동(Navigation Compose의 경로): 첫 화면 이동이 생기는 티켓
  - 오늘 화면 화이트 모드의 밝은 상태 바 아이콘(코랄 머리 영역 위): 오늘 화면 티켓. 이번에는 모든 탭이 `page` 바탕이라 상태 바 아이콘은 모드를 따른다.
  - 테마 아이콘(Android 13 단색 아이콘): 디자인에 없다(`design/icon/README.md`). 시스템은 테마 아이콘을 켠 기기에서도 원래 아이콘을 보인다.
- 먼저 필요: #11

## 수용 기준
번호는 iOS 짝(#11)과 같다. 결과가 iOS와 다른 곳만 "Android" 표시를 붙인다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 앱을 설치한다 | 런처의 앱 이름은 `약먹었개`이고, 아이콘은 `design/icon/android-adaptive-foreground-1024.png`와 `android-adaptive-background-1024.png`로 만든 적응형 아이콘이다 | 05-prompts 1-Android, 04 4절 앱 아이콘 |
| AC-2 | 앱을 실행한다 | 아래에 탭 4개가 왼쪽부터 오늘(clock), 약(pill), 기록(cal), 가족(users) 순서로 보이고 오늘이 켜져 있다 | 14-components 8절 AppTabBar, 04 6절 하단 탭 4개 |
| AC-3 | 꺼진 탭을 누른다 | 그 탭이 켜지고 그 탭의 화면이 애니메이션 없이 바로 보인다. 앞의 탭은 꺼진다 | 12-motion "탭 바꾸기" |
| AC-4 | 켜진 탭을 다시 누른다 | 켜진 탭과 화면이 그대로다 | 12-motion "탭 바꾸기" |
| AC-5 | TalkBack으로 탭 바를 읽는다 (Android) | 탭마다 이름(오늘, 약, 기록, 가족)을 읽고, 켜진 탭은 선택됨으로 읽는다. 탭마다 누를 곳은 44×44dp 이상이다 | `.claude/rules/android.md` 접근성, 14-components 0절 누를 곳 |
| AC-6 | [화면] 탭 바를 화이트·다크·큰 글자로 본다 | App-2-Home(화이트, 다크)의 탭 바와 iOS 스크린샷(`docs/shots/ios/`)과 같다: 아이콘 23, 글자 11, 켜짐 accent·700, 꺼짐 hint, `tab` 바탕, 위 `line` 1. 큰 글자(1.3배)에서 탭 이름이 잘리지 않는다 | App-2-Home, dark/App-2-Home, 14-components 8절, android/CLAUDE.md 글자 크기 |
| AC-7 | 앱이 글자를 그린다 | Pretendard Medium·SemiBold·Bold·ExtraBold가 `res/font`에 있고 `Pretendard` 글꼴 가족이 네 굵기를 쓴다 | 04 4절 글꼴, 14-components 0절 |
| AC-8 | 공유 저장소의 이름을 읽는다 | Android는 해당 없음. 위젯이 같은 앱 프로세스에서 데이터를 읽는다 | 04 11절 데이터 나눔 |
| AC-9 | Release로 빌드한다 | Android는 이번에 해당 없음. 외부 키를 쓰는 곳이 없다. 임시 값 검사는 키를 처음 넣는 티켓(#41)이 더한다 | `docs/credentials.md` |
| AC-10 | [문서] 모듈을 본다 | `:core:domain`은 Android 의존성이 없는 `kotlin("jvm")` 모듈이고, `:core:designsystem`은 `:core:domain`, `:core:data`를 가져오지 않는다 | architecture.md 의존 방향, ADR-0006 |
| AC-11 | 앱을 실행한다 (Android) | 화면이 상태 바와 내비게이션 바 뒤까지 그려지고(edge-to-edge), 탭 바 바탕이 내비게이션 바 자리까지 덮는다. 상태 바 아이콘은 화이트 모드에서 어둡고 다크 모드에서 밝다 | android/CLAUDE.md edge-to-edge, 04 4절 |
| AC-12 | [문서] Release 설정을 본다 (Android) | Release 빌드는 R8 축소를 켜고, 매니페스트는 평문 통신을 켜지 않고 백업을 끈다 | architecture.md 보안의 기본, `.claude/rules/android.md` 보안, ADR-0010 |

## AI가 정한 것
- 모듈 경로는 `android/app`, `android/core/designsystem`, `android/core/domain`, `android/core/data`다. 패키지는 `app.yakmeogeotgae`(앱), `app.yakmeogeotgae.core.designsystem`, `app.yakmeogeotgae.core.domain`, `app.yakmeogeotgae.core.data`다. dev-kit의 패키지 줄을 그대로 쓴다.
- 탭은 enum `AppTab`(`Today`, `Medication`, `History`, `Family`)이고 순서는 iOS와 같다. 문구 키는 iOS와 같은 `tab_today`, `tab_medication`, `tab_history`, `tab_family`다. 앱 이름 키는 `app_name`이다.
- 탭 화면의 이름은 `TodayScreen`, `MedicationListScreen`, `HistoryScreen`, `FamilyScreen`이고, 파일은 `feature/today`, `feature/medication`, `feature/history`, `feature/family` 아래에 둔다(04 3절, android/CLAUDE.md).
- `AppTabBar`는 `:core:designsystem`에 두고 값(이름, 아이콘, 선택)만 받는다. `AppTab`은 `:app`에 둔다. 뿌리 화면 `RootScreen`은 `Scaffold(bottomBar = AppTabBar)`로 그린다(14-components 12절).
- `RootScreen`은 켜진 탭의 화면 하나만 그린다. iOS와 같다. 탭 선택은 `rememberSaveable`에 둬서 프로세스 복원 뒤에도 남는다. 화면은 iOS와 같이 세로로 고정한다(`ios/project.yml`). 시스템이 고정을 무시하는 큰 화면(최소 폭(sw) 600dp 이상)에서는 탭 바가 옆쪽 내비게이션 바와 컷아웃만큼 안으로 들어온다. 뷰모델은 아직 없다.
- 뒤로 가기는 플랫폼 기본을 따른다. 어느 탭에서든 뒤로 가기는 앱을 닫는다(14-components 12절 "두 플랫폼이 다르게 해도 되는 것").
- 탭 바의 위 안쪽 여백은 iOS와 같은 `Space.s8`이고, 아래는 `max(내비게이션 바 높이, Space.s4)`다. iOS는 아래 안전 영역에서 `Space.s8`을 빼지만, Android 제스처 막대(24dp)는 iOS 홈 인디케이터 자리(34pt)보다 낮아 빼면 큰 글자에서 탭 이름이 막대에 닿는다. 빼지 않으면 탭 이름 아래가 화면 끝에서 약 24dp로, 시안(약 30pt)에 가깝다.
- 누름 효과 `Modifier.pressScale`과 동작 줄이기는 dev-kit `Motion.kt`의 것을 쓴다. 물결(ripple)은 끈다.
- 앱 아이콘은 `mipmap-anydpi-v26`의 적응형 아이콘 XML과 밀도별 전경·배경 PNG다. minSdk 26이라 레거시 아이콘은 두지 않는다.
- 단위 테스트는 Robolectric과 Compose UI 테스트로 JVM에서 돌린다. `scripts/check.sh android`와 CI(Ubuntu)가 에뮬레이터 없이 AC-2~AC-5, AC-7을 확인한다.
- dev-kit에서 복사한 토큰 파일은 ktlint 검사에서 뺀다. dev-kit과 견주기 쉽게 모양을 그대로 둔다. 빌드하려고 고친 곳은 PR 본문에 적는다.
- `allowBackup`은 끈다. 아직 저장하는 값이 없고, 토큰 파일을 넣는 티켓이 백업 규칙을 다시 정하지 않아도 된다.
