# Spec: Android 스플래시, 로그인, 약관, 가입

- 상태: 승인
- 티켓: #19
- 관련: iOS 짝 `docs/spec/17-ios-login-signup.md`, `docs/05-prompts.md` 3-Android, `docs/04-native-spec.md` 5절 에픽 1·6절·9절, `policy/member.md` MEM-1·2·3·6·7·8·11·13, `policy/family.md` FAM-19, 위키 `features/member-login.md` "처음 시작한다", `design/10-exceptions-and-copy.md` 0절·1절·7절, `design/12-motion-and-interactions.md` M13-Splash, 화면 H1-Splash·App-1-Login·A1-Terms·A2-SignupProfile, `docs/architecture.md`, ADR-0004, ADR-0009, ADR-0010, `docs/spec/14-android-components.md`

## 목표
앱을 열면 로그인 상태를 확인해 알맞은 곳으로 보낸다. 처음 쓰는 사람은 카카오나 Apple로 시작해 약관에 동의하고 닉네임과 아이콘을 정해 가입한다. 소셜 로그인은 목으로 성공한다. iOS(#17)와 같은 이름, 같은 필드, 같은 동작, 같은 문구다.

## 범위
- 할 것:
  - 시작 흐름: Splash → Login → Terms → SignupProfile → FamilyStart, 로그인한 상태의 Splash → FamilyStart 또는 탭 화면(04 6절)
  - 화면 4개: H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile (화이트, 다크, 큰 글자)
  - `:core:domain`: `NicknameRules`, `ProfileIcons`, `SocialProvider`, `AuthTokens`, `SignupRequest`
  - `:core:data`: 로그인·가입 API(`ApiClient`, `MockApiClient`), `LoginResult`, `SignupResult`, `ApiError.AlreadySignedUp`, `AuthRepository`, `TokenStore`, `InMemoryTokenStore`, `AppError`
  - `:app`: `KeystoreTokenStore`(Keystore로 암호화한 DataStore), `SocialLoginClient`의 목 구현, `AppFlow`, 뷰모델 4개, 디버그 실행 인자
  - `:core:designsystem`: `AppTextField`의 글자 수 주입(iOS #17과 같음)
- 안 할 것: iOS #17의 "안 할 것"과 같다.
  - 실제 카카오·Apple 로그인(#41, #42의 Android 짝), 실제 API(#44). 지금은 목이 항상 성공한다. `SocialLoginClient` 뒤에서 바꿔 끼운다.
  - B1-FamilyStart 화면의 내용: #18의 Android 짝. 이번에는 빈 `FamilyStartScreen`으로 이동만 한다.
  - 마지막으로 본 가족의 저장과 가족 고르기: #18의 Android 짝. 이번에는 가족이 있으면 탭 화면으로 간다.
  - 로그인 만료 다이얼로그(NOTI-8), 토큰 재발급, 로그아웃: #34, #37, #44
  - 스플래시에서 회원 정보를 불러오지 못한 경우(오프라인, 5xx)의 전체 화면 오류: #37. 그때까지 스플래시에 머문다.
  - 약관과 개인정보 처리방침 문서: 기획이 정하지 않았다(`features/member-login.md` "정하지 않은 것"). `보기`는 빌드 설정의 주소를 연다. 지금 주소는 `PLACEHOLDER_` 임시 값이라 눌러도 아무것도 열리지 않는다.
  - 만 14세 미만으로 확인된 계정의 처리: 기획이 정하지 않았다(MEM-13 "정하지 않은 것").
- 먼저 필요: #17 (병합됨), #16 (병합됨), #14 (병합됨)

## 수용 기준
번호는 iOS 짝(#17)과 같다. 결과가 iOS와 다른 곳만 "Android" 표시를 붙인다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 이 기기에 저장된 토큰이 없을 때 앱을 연다 | 스플래시 뒤 로그인 화면으로 간다 | 04 6절, `features/member-login.md` 1 |
| AC-2 | 토큰이 있고 속한 가족이 없을 때 앱을 연다 | 스플래시 뒤 가족 시작 화면으로 간다 | FAM-19, 04 6절 |
| AC-3 | 토큰이 있고 속한 가족이 있을 때 앱을 연다 | 스플래시 뒤 탭 화면(오늘)으로 간다 | 04 6절 |
| AC-4 | 토큰이 있는데 서버가 401로 답한다 | 저장된 토큰을 지우고 로그인 화면으로 간다 | 04 9절 401 |
| AC-5 | 스플래시가 보인다 | 마스코트가 0.6→1.05→1배로 튀고 이름과 한 줄 소개가 페이드업한다. 확인이 끝나면 바로 넘어간다. 동작 줄이기가 켜지면 정지 화면이다 | M13-Splash |
| AC-6 | 로그인 화면에서 카카오나 Apple로 시작하고, 그 계정으로 가입한 회원이 있다 | 토큰을 저장하고 AC-2, AC-3의 규칙으로 간다 | MEM-1, MEM-2, `features/member-login.md` 2 |
| AC-7 | 로그인 화면에서 시작하고, 그 계정으로 가입한 회원이 없다(404 `MEMBER_NOT_SIGNED_UP`) | 약관 화면으로 간다. 토큰은 아직 저장하지 않는다 | MEM-3, 백엔드 spec 21 AC-3 |
| AC-8 | 소셜 로그인을 사용자가 취소한다 | 아무것도 보이지 않고 로그인 화면에 머문다 | MEM-1, 10-exceptions 1절 |
| AC-9 | 소셜 로그인이나 로그인 API가 실패한다(취소가 아님) | 다이얼로그 `로그인하지 못했어요` / `카카오 로그인을 마치지 못했어요. 잠시 뒤에 다시 시도해 주세요.`(Apple이면 `Apple 로그인을`), 버튼 `확인`. 로그인 화면에 머문다 | MEM-1, 10-exceptions 1절 |
| AC-10 | 로그인 중에 시작 버튼을 다시 누른다 | 요청을 한 번만 보낸다 | MEM-1 |
| AC-11 | 약관 화면에서 필수 3개를 모두 체크하지 않았다 | `동의하고 계속하기`가 꺼져 있다 | MEM-13, 10-exceptions 1절 |
| AC-12 | 약관 화면에서 `모두 동의해요`를 누른다 | 3개가 모두 켜지고, 다시 누르면 모두 꺼진다. 3개를 하나씩 모두 켜면 `모두 동의해요`도 켜진다 | MEM-13, A1-Terms |
| AC-13 | 약관 화면에서 3개를 모두 체크하고 `동의하고 계속하기`를 누른다 | 가입 프로필 화면으로 간다 | MEM-3, MEM-13 |
| AC-14 | 약관 화면을 본다 | 만 14세 미만 안내 `만 14세 미만은 가입할 수 없어요. 생년월일은 받지 않아요.`가 있다. 생년월일을 받는 칸이 없다 | MEM-13, 10-exceptions 1절 |
| AC-15 | 가입 프로필 화면을 처음 연다 | 아이콘 8개 중 아무것도 골라 두지 않았고, `시작하기`가 꺼져 있다 | MEM-11, 10-exceptions 1절 |
| AC-16 | 닉네임을 입력한다 | 앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄인 값의 글자 수(유니코드 코드 포인트)를 `n/30`으로 보여 준다 | MEM-7 |
| AC-17 | 닉네임을 적었다가 모두 지우거나 공백만 적는다 | 입력을 멈추고 0.4초 뒤 칸 아래에 `닉네임을 1자 이상 적어 주세요`(빨강)를 보여 준다 | MEM-7, 10-exceptions 0절·1절 |
| AC-18 | 닉네임이 31자 이상이다 | 31자째부터 입력은 받고, 0.4초 뒤 `30자까지 쓸 수 있어요`를 보여 주고 글자 수를 빨강으로 보여 준다. 30자는 받는다 | MEM-7, 10-exceptions 1절 |
| AC-19 | 닉네임에 한글 낱자, 기호, 이모지, 한자, 보이지 않는 문자가 있다 | 0.4초 뒤 `한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요`를 오류로 보여 준다. `누나`, `Mom2`, `콩이 누나`는 받는다 | MEM-8, 10-exceptions 1절 |
| AC-20 | 아이콘을 골랐고 닉네임이 규칙에 맞는다 | `시작하기`가 켜진다. 둘 중 하나라도 아니면 꺼져 있다 | MEM-3, MEM-11, 10-exceptions 0절 |
| AC-21 | `시작하기`를 누른다 | 소셜 토큰, 동의 3개, 줄인 닉네임, 고른 아이콘으로 가입을 요청한다. 성공하면 토큰을 저장하고 가족 시작 화면으로 간다 | MEM-3, `features/member-login.md` 4, 백엔드 spec 15 |
| AC-22 | 가입 요청이 실패한다(오프라인, 5xx) | 다이얼로그 `저장하지 못했어요` / `인터넷 연결을 확인하고 다시 시도해 주세요. 적은 내용은 그대로 있어요.`, 버튼 `닫기`·`다시 시도`. 닉네임과 아이콘은 그대로다 | 10-exceptions 7절 |
| AC-23 | 가입 요청이 409(그 계정으로 이미 가입함)로 거절된다 | 같은 소셜 토큰으로 로그인해 AC-6처럼 들어간다 | MEM-2, 백엔드 spec 15 AC-14 |
| AC-24 | 가입을 마치기 전에 앱을 닫고 다시 연다 | 토큰이 저장되지 않아 로그인 화면부터 다시 한다 | MEM-3, 10-exceptions 1절 |
| AC-25 | 약관이나 가입 프로필 화면에서 뒤로 간다 (Android) | 화면 위 뒤로 버튼과 시스템 뒤로 가기 모두 이전 화면으로 간다. 가입 프로필에서 약관으로 돌아가면 체크가 그대로다. 로그인 화면에서 시스템 뒤로 가기는 앱을 닫는다 | 04 6절, 14-components 12절 플랫폼 메모 |
| AC-26 | 토큰을 저장한다 (Android) | Android Keystore의 AES 키로 암호화한 DataStore에만 둔다. 그 파일은 클라우드 백업과 기기 이전에서 빠진다. 토큰, 소셜 토큰, 닉네임을 로그에 남기지 않는다 | architecture.md 보안의 기본, ADR-0010, `.claude/rules/android.md` 보안 |
| AC-27 | [화면] H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile을 화이트·다크·큰 글자로 본다 | 시안 PNG(`design/screens/`, `dark/`)와 같다. 큰 글자에서 글자가 잘리지 않고 화면이 스크롤된다 | H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile |

## 데이터와 API
iOS #17의 "데이터와 API"와 같다. Kotlin의 이름만 적는다.

### ApiClient에 더하는 것
| 함수 | 결과 | 오류 |
|---|---|---|
| `login(provider, providerToken)` | `LoginResult`: `SignedIn(tokens: AuthTokens)`, `NeedsSignup` (404 `MEMBER_NOT_SIGNED_UP`) | 401, 5xx |
| `signup(request: SignupRequest)` | `SignupResult(tokens: AuthTokens, member: Member)` | 400, 401, 409 이미 가입함, 5xx |

- `SocialProvider`: `KAKAO`, `APPLE`
- `AuthTokens`: `accessToken`, `refreshToken`
- `SignupRequest`: `provider`, `providerToken`, `nickname`, `profileIcon`, `termsAgreed`, `privacyAgreed`, `ageConfirmed` (백엔드 spec 15)
- `ApiError`에 `AlreadySignedUp`(409 `MEMBER_ALREADY_SIGNED_UP`)를 더한다.

### 목
- `MockApiClient(socialAccountSignedUp = true)`: 소셜 계정이 이미 회원인지. 기본은 `true`(태풍)다.
- `login`: 회원이면 `SignedIn`, 아니면 `NeedsSignup`이다.
- `signup`: `NicknameRules`, 아이콘 8개, 동의 3개를 검사해 어기면 `BadRequest`다. 이미 회원이면 `AlreadySignedUp`이다. 성공하면 새 회원(`m-new`)이 지금 회원이 되고, 그 회원은 속한 가족이 없다(`families()`가 빈 목록).
- `simulateFailure(error)`, `simulateFamiliesFailure(error)`: iOS와 같다.

### 모듈에 두는 것
| 타입 | 모듈 | 맡는 일 |
|---|---|---|
| `NicknameRules` | `:core:domain` | `normalize`(MEM-7 줄이기), `count`(코드 포인트), `validate(): NicknameError?`(`EMPTY`, `INVALID_CHARACTERS`, `TOO_LONG`) |
| `ProfileIcons.all` | `:core:domain` | 회원 아이콘 8개 코드: `sun`, `flower`, `leaf`, `cloud`, `star`, `moon`, `heart`, `drop`. 화면은 `:core:designsystem`의 `MemberIcon`으로 바꾼다 |
| `TokenStore` | `:core:data` | 인터페이스: `load(): AuthTokens?`, `save(tokens)`, `clear()`. 테스트용 `InMemoryTokenStore` |
| `AuthRepository` | `:core:data` | `restore(): LaunchDestination`, `login(provider, providerToken): LoginOutcome`, `signup(request): LaunchDestination` |
| `LaunchDestination` | `:core:data` | `LOGIN`, `FAMILY_START`, `MAIN` |
| `AppError` | `:core:data` | architecture.md의 7개(Conflict, Cooldown, Forbidden, NotFound, Unauthorized, Offline, Server)와 `ApiError`·`IOException`의 변환 |

## AI가 정한 것
- iOS #17의 "AI가 정한 것"을 그대로 따른다: 닉네임 오류의 순서(`EMPTY` → `INVALID_CHARACTERS` → `TOO_LONG`), 빈 오류는 한 번이라도 입력한 뒤에만 보임, 오류가 없을 때의 회색 힌트, 줄인 값으로 센 글자 수, 아이콘 코드(모음 티켓 #46), 가입 소셜 토큰은 메모리에만 둠, `SocialLoginError.Canceled`·`Failed`, 스플래시 최소 시간 없음.
- `AuthRepository`, `TokenStore`, `AppError`, `LaunchDestination`, `LoginOutcome`은 `:core:data`에 둔다. iOS는 YakCore 하나지만 Android는 API와 저장소가 `:core:data`에 있다(architecture.md 계층). 모델과 규칙(`NicknameRules`, `ProfileIcons`, `SocialProvider`, `AuthTokens`, `SignupRequest`)은 `:core:domain`에 둔다.
- `AppError`는 `ApiError`를 바꾸고, `java.io.IOException`(연결 실패, 시간 초과)을 `Offline`으로 바꾼다. 그 밖은 `Server`다. iOS의 `URLError` 변환과 같은 뜻이다. `CancellationException`은 바꾸지 않고 다시 던진다(`.claude/rules/android.md`).
- `KeystoreTokenStore`는 `:app`의 `platform/`에 둔다. Keystore의 AES-256-GCM 키(별칭 `yak_token_key`)로 토큰 JSON을 암호화하고, 암호문과 IV를 Preferences DataStore 파일 `yak_tokens`에 둔다. 복호화하지 못하면(키가 사라짐) 값을 지우고 토큰이 없는 것으로 본다. 암호화는 `TokenCipher` 인터페이스 뒤에 두어 단위 테스트는 소프트웨어 AES 키로 돌린다. Robolectric은 Android Keystore를 흉내 내지 못한다.
- `data_extraction_rules.xml`은 이미 모든 파일을 백업에서 뺀다(`allowBackup=false`). DataStore 파일(`datastore/yak_tokens.preferences_pb`)을 이름으로 다시 적어 AC-26을 문서로 남긴다.
- 화면 이동: `AppFlow`(`@ActivityRetainedScoped`)가 `phase`(`SPLASH`, `ONBOARDING`, `FAMILY_START`, `MAIN`)와 가입 초안(`SignupDraft`)을 가진다. 로그인·약관·가입 프로필은 Navigation Compose의 타입 있는 경로 `OnboardingRoute.Login`, `OnboardingRoute.Terms`, `OnboardingRoute.SignupProfile`이다(architecture.md 화면 이동). iOS는 로그인 화면이 `NavigationStack`의 뿌리라 경로에 없지만, Navigation Compose는 시작 경로가 있어야 해 `Login`을 더한다.
- 뷰모델은 Hilt `@HiltViewModel`이고 `AppFlow`를 주입받아 `go(destination)`, `startSignup(provider, providerToken)`으로 큰 단계와 초안만 바꾼다. 경로를 쌓는 일은 화면이 받은 람다(`onNeedsSignup`, `onContinue`)가 `NavController`로 한다. 뷰모델은 이동을 구현하지 않는다(architecture.md 계층의 책임).
  - 로그인 뷰모델은 회원이 아니면 상태에 `needsSignup = true`를 두고, 화면이 그 값을 보고 약관으로 간 뒤 `SignupShown` 행동으로 되돌린다(ADR-0004 UiState 하나).
  - 약관 화면은 `canContinue`일 때만 `onContinue`를 부른다. 경로가 로그인으로 돌아오면 `AppFlow.clearDraft()`로 초안을 지운다(iOS의 빈 경로와 같음).
- 0.4초 지연(`StartTiming.ERROR_DELAY_MS`)은 `viewModelScope`의 `delay`로 기다린다. 테스트는 Main 디스패처를 `StandardTestDispatcher`로 바꿔 가상 시간을 넘긴다.
- 약관 `보기`의 주소는 `android/gradle.properties`의 `yak.termsUrl`, `yak.privacyUrl`을 `BuildConfig`로 넣는다. 값이 `PLACEHOLDER_`이거나 https가 아니면 `LegalLinks`가 null로 두고, 눌러도 아무것도 하지 않는다. 열 때는 시스템 브라우저(`Intent.ACTION_VIEW`)다.
- 릴리스 빌드: `:app:verifyReleaseConfig`가 `yak.*` 값에 `PLACEHOLDER_`가 남아 있으면 실패하고, `assembleRelease`, `bundleRelease`가 이 작업에 기댄다(`docs/credentials.md`). 목 API를 쓰는 동안 `yak.apiBaseUrl`이 임시 값이라 릴리스 꾸러미는 만들어지지 않는다(iOS의 Release 컴파일 차단과 같은 뜻). `scripts/check.sh`의 `:app:compileReleaseKotlin`(디버그 전용 코드의 릴리스 짝 확인)은 그대로 통과한다.
- 디버그 실행 인자는 인텐트 추가 값이다(#14와 같은 방식). 뜻은 iOS와 같다: `--es yakSession none|member`, `--ez yakSocialSignedUp true`, `--es yakScreen splash|login|terms|signupProfile`, `--ez yakFillSample true`, `--es yakNickname <값>`. 읽는 코드는 `app/src/debug`에, 아무것도 읽지 않는 같은 이름의 짝은 `app/src/release`에 둔다.
- 시스템 스플래시(Android 12+)는 따로 그리지 않는다. 창 바탕(`windowBackground`)을 accent 색으로 두어 첫 프레임이 H1과 같은 색이다(iOS 실행 화면 색과 같은 뜻). 창 바탕은 Compose가 그리기 전에만 보인다.
- 시작 화면만 쓰는 크기 값은 iOS `StartLayout`, `StartFont`와 같은 이름과 값으로 `feature/start/StartLayout.kt`에 둔다.
- 로그인 화면에서 시스템 뒤로 가기는 Navigation Compose의 기본대로 앱을 닫는다. 화면 이동 애니메이션은 Navigation Compose의 기본(페이드)을 쓴다(12-motion "화면 이동: Android 페이드스루").
