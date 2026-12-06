# 아키텍처

- 상태: 승인

두 앱은 같은 구조를 플랫폼의 말로 따로 만든다. 이름은 `design/14-components.md` 12절과 `docs/04-native-spec.md` 3절을 따른다.

## 스택
| 항목 | iOS | Android | ADR |
|---|---|---|---|
| UI | SwiftUI, iOS 17+, Swift 6 (엄격한 동시성) | Jetpack Compose, minSdk 26 | ADR-0001 |
| 프레젠테이션 패턴 | MVVM, `@Observable` 뷰모델 | MVVM + 단방향 흐름(UiState 하나, Action) | ADR-0003, ADR-0004 |
| 계층 | View → ViewModel → Repository → ApiClient. UseCase는 필요할 때만 | 같음 | ADR-0005 |
| 모듈 | 앱 타깃 + 로컬 패키지 `YakKit` (`YakDesign`, `YakCore`) | `:app`, `:core:designsystem`, `:core:domain`, `:core:data` | ADR-0006 |
| 프로젝트 파일 | XcodeGen | Gradle Kotlin DSL + 버전 카탈로그 | ADR-0007 |
| 의존성 주입 | 생성자 주입 + `Environment` | Hilt | ADR-0009 |
| 네트워크 | `URLSession` + `Codable` | Retrofit + OkHttp + kotlinx.serialization | ADR-0009 |
| 저장 | 토큰 Keychain(접근 그룹), 설정 App Group `UserDefaults` | 토큰 DataStore + Keystore 암호화, 설정 DataStore | ADR-0010 |
| 테스트 | Swift Testing, UI는 XCTest | JUnit, Compose UI 테스트 | |
| 코드 모양 | SwiftFormat | ktlint | ADR-0008 |
| CI | GitHub Actions (macOS, Ubuntu) | | ADR-0011 |

## 의존 방향
```
iOS      App ──▶ YakDesign ──▶ (없음)
          └────▶ YakCore   ──▶ Foundation만
Android  :app ──▶ :core:designsystem
          ├───▶ :core:data ──▶ :core:domain
          └───▶ :core:domain (순수 Kotlin)
```

- `YakCore`, `:core:domain`, `:core:data`는 UI 프레임워크(SwiftUI, UIKit, Compose)를 **절대** 가져와서는 안 된다. 나중에 위젯과 워치가 그대로 쓴다(`docs/04-native-spec.md` 11절).
- `YakDesign`, `:core:designsystem`은 모델과 API를 **절대** 가져와서는 안 된다. 부품은 값(문자열, 상태 enum)만 받는다.
- 화면(`Features/`, `feature/`)끼리는 서로 **절대** 가져와서는 안 된다. 화면 이동은 앱의 경로 enum이 맡는다.

## 계층의 책임
| 계층 | 맡는 일 | 하지 않는 일 |
|---|---|---|
| Screen (View, Composable) | 상태를 그리고 사용자의 행동을 Action으로 넘긴다 | 네트워크, 시간 판정, 문자열 조합의 규칙 |
| ViewModel | 화면 상태 하나(UiState)를 만들고 Action을 처리한다. 낙관적 반영과 되돌림 | 화면 이동 구현, 플랫폼 API 직접 호출 |
| UseCase (선택) | 여러 Repository를 묶거나 규칙이 복잡한 동작 | 단순 조회의 전달 |
| Repository | 서버 호출, 응답을 모델로 변환, 오류를 `AppError`로 변환 | 화면 상태 |
| ApiClient | HTTP 요청 하나. 구현은 Live와 Mock | 재시도 정책 밖의 업무 규칙 |
| TimeRules, Josa | 시간 판정, 조사 처리. 순수 함수 | 현재 시각을 직접 읽기 |

- 시간 판정(기록 가능, 놓침, 마감, 취소, 잔소리)은 `TimeRules`만 **반드시** 해야 한다. 현재 시각은 시계(iOS `AppClock`, Android `java.time.Clock`)로 주입받는다.
- 문구는 `10-exceptions-and-copy.md`를 그대로 쓰고, iOS `Localizable.xcstrings`와 Android `strings.xml`의 키 이름을 **반드시** 같게 둬야 한다.

## 상태와 데이터 흐름
- 서버 상태가 진실의 원천이다. ViewModel은 누른 즉시 화면에 반영하고, 실패하거나 충돌하면 원래 값으로 되돌린 뒤 서버 값으로 다시 불러온다.
- 앱은 오프라인일 때 누른 기록을 **절대** 쌓아 두어서는 안 된다(DOSE-3).
- 오류는 Repository가 `AppError`(conflict, cooldown, forbidden, notFound, unauthorized, offline, server)로 바꾼다. 화면에 보일 것은 `docs/04-native-spec.md` 9절의 표를 따른다.
- 화면은 진입, 앱이 앞으로 옴(iOS `scenePhase`, Android `ON_START`), 다음 경계 시각에 다시 불러온다.

## 화면 이동
- iOS는 `NavigationStack` + 경로 enum, Android는 Navigation Compose의 타입 있는 경로다. 경로 이름은 두 앱이 같다.
- 시트, 다이얼로그, 토스트는 앱 전체의 한 곳(오버레이 호스트)이 띄운다. 화면은 요청만 보낸다.

## 보안의 기본
OWASP MASVS 2.x를 기준으로 한다(ADR-0010).

- 토큰은 iOS Keychain(`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, 접근 그룹), Android Keystore로 암호화한 DataStore에만 둔다.
- 앱은 HTTPS만 쓴다. iOS ATS 예외와 Android `cleartextTrafficPermitted`를 **절대** 켜서는 안 된다.
- 앱은 토큰, 초대 코드, 닉네임, 반려동물 이름을 로그에 **절대** 남겨서는 안 된다. 릴리스 빌드는 디버그 로그를 끈다.
- 비밀 값(Firebase 설정, 서명 키, 카카오 키)은 저장소 밖에 두고 CI는 GitHub Secrets로 받는다.
- 딥링크와 푸시의 값(가족 ID, 복용 ID)은 서버에서 다시 확인하기 전에 믿지 않는다.
- Android는 `allowBackup`을 끄거나 토큰 파일을 백업 규칙에서 뺀다.

## 성능의 기본
- 목록은 iOS `LazyVStack`/`List`, Android `LazyColumn`에 안정된 `id`/`key`를 준다.
- Compose는 화면 상태를 불변 data class로 두고, 자주 바뀌는 값은 람다 수정자로 읽어 다시 그리기를 줄인다.
- SwiftUI는 뷰모델의 바뀌는 값만 읽게 화면을 작은 뷰로 나눈다. `body`에서 정렬, 날짜 계산, 문자열 조합을 하지 않는다.
- 이미지 그림은 벡터를 쓰고, 모션은 `Motion`의 값만 쓴다.

## 테스트
| 대상 | 방식 |
|---|---|
| TimeRules | `shared/time-rules-cases.json`의 모든 사례 (두 앱) |
| Josa, 모델 변환, Repository의 오류 변환 | 단위 테스트 |
| ViewModel | 가짜 ApiClient와 고정 시각으로 상태 변화 확인 |
| 화면 | 스크린샷을 `design/screens/`와 비교 (디자인 리뷰어) |

규칙은 `.claude/rules/testing.md`에 있다.
