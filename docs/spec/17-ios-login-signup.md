# Spec: iOS 스플래시, 로그인, 약관, 가입

- 상태: 승인
- 티켓: #17
- 관련: `docs/05-prompts.md` 3-iOS, `docs/04-native-spec.md` 5절 에픽 1·6절·9절, `policy/member.md` MEM-1·2·3·6·7·8·11·13, `policy/family.md` FAM-19, 위키 `features/member-login.md` "처음 시작한다", `design/10-exceptions-and-copy.md` 0절·1절·7절, `design/12-motion-and-interactions.md` M13-Splash, 화면 H1-Splash·App-1-Login·A1-Terms·A2-SignupProfile, 백엔드 `docs/spec/15-kakao-signup.md`·`21-kakao-login.md`·`19-apple-signup-login.md`, `docs/architecture.md`, ADR-0010

## 목표
앱을 열면 로그인 상태를 확인해 알맞은 곳으로 보낸다. 처음 쓰는 사람은 카카오나 Apple로 시작해 약관에 동의하고 닉네임과 아이콘을 정해 가입한다. 소셜 로그인은 목으로 성공한다.

## 범위
- 할 것:
  - 시작 흐름: Splash → Login → Terms → SignupProfile → FamilyStart, 로그인한 상태의 Splash → FamilyStart 또는 탭 화면(04 6절)
  - 화면 4개: H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile (화이트, 다크, 큰 글자)
  - YakCore: 로그인·가입 API(`ApiClient`, `MockApiClient`), `AuthRepository`, `TokenStore`, `NicknameRules`, `AppError`
  - App: `KeychainStore`(토큰), `SocialLoginClient`의 목 구현
- 안 할 것:
  - 실제 카카오·Apple 로그인(#41, #42), 실제 API(#44). 지금은 목이 항상 성공한다. `SocialLoginClient` 뒤에서 바꿔 끼운다.
  - B1-FamilyStart 화면의 내용: #18. 이번에는 빈 `FamilyStartScreen`으로 이동만 한다.
  - 마지막으로 본 가족의 저장과 가족 고르기: #18. 이번에는 가족이 있으면 탭 화면으로 간다.
  - 로그인 만료 다이얼로그(NOTI-8), 토큰 재발급, 로그아웃: #34, #37, #44
  - 스플래시에서 회원 정보를 불러오지 못한 경우(오프라인, 5xx)의 전체 화면 오류: #37. 그때까지 스플래시에 머문다.
  - 약관과 개인정보 처리방침 문서: 기획이 정하지 않았다(`features/member-login.md` "정하지 않은 것"). `보기`는 Info.plist의 주소를 연다. 지금 주소는 `PLACEHOLDER_` 임시 값이라 눌러도 아무것도 열리지 않는다.
  - 만 14세 미만으로 확인된 계정의 처리: 기획이 정하지 않았다(MEM-13 "정하지 않은 것").
  - Android 옮기기: #19
- 먼저 필요: #15, #12(공용 부품)

## 수용 기준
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
| AC-25 | 약관이나 가입 프로필 화면에서 뒤로 간다 | 이전 화면으로 간다. 가입 프로필에서 약관으로 돌아가면 체크가 그대로다 | 04 6절, 14-components 12절 플랫폼 메모 |
| AC-26 | 토큰을 저장한다 | Keychain(`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, 접근 그룹)에만 둔다. 토큰, 소셜 토큰, 닉네임을 로그에 남기지 않는다 | architecture.md 보안의 기본, ADR-0010 |
| AC-27 | [화면] H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile을 화이트·다크·큰 글자로 본다 | 시안 PNG(`design/screens/`, `dark/`)와 같다. 큰 글자에서 글자가 잘리지 않고 화면이 스크롤된다 | H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile |

## 데이터와 API
### ApiClient에 더하는 것
| 함수 | 결과 | 오류 |
|---|---|---|
| `login(provider:providerToken:)` | `LoginResult`: `signedIn(AuthTokens)`, `needsSignup` (404 `MEMBER_NOT_SIGNED_UP`) | 401, 5xx |
| `signup(_ request: SignupRequest)` | `SignupResult(tokens: AuthTokens, member: Member)` | 400, 401, 409 이미 가입함, 5xx |

- `SocialProvider`: `KAKAO`, `APPLE`
- `AuthTokens`: `accessToken`, `refreshToken`
- `SignupRequest`: `provider`, `providerToken`, `nickname`, `profileIcon`, `termsAgreed`, `privacyAgreed`, `ageConfirmed` (백엔드 spec 15)
- `ApiError`에 `alreadySignedUp`(409 `MEMBER_ALREADY_SIGNED_UP`)를 더한다.

### 목
- `MockApiClient(socialAccountSignedUp:)`: 소셜 계정이 이미 회원인지. 기본은 `true`(태풍)다.
- `login`: 회원이면 `signedIn`, 아니면 `needsSignup`이다.
- `signup`: `NicknameRules`, 아이콘 8개, 동의 3개를 검사해 어기면 `badRequest`다. 이미 회원이면 `alreadySignedUp`이다. 성공하면 새 회원(`m-new`)이 지금 회원이 되고, 그 회원은 속한 가족이 없다(`families()`가 빈 목록).

### YakCore
| 타입 | 맡는 일 |
|---|---|
| `NicknameRules` | `normalize(_:)`(MEM-7 줄이기), `count(_:)`(코드 포인트), `validate(_:) -> NicknameError?`(`empty`, `invalidCharacters`, `tooLong`) |
| `ProfileIcons.all` | 회원 아이콘 8개 코드: `sun`, `flower`, `leaf`, `cloud`, `star`, `moon`, `heart`, `drop`. 화면은 YakDesign의 `MemberIcon(rawValue:)`로 바꾼다 |
| `TokenStore` | 프로토콜: `load() -> AuthTokens?`, `save(_:)`, `clear()`. 테스트용 `InMemoryTokenStore` |
| `AuthRepository` | `restore() -> LaunchDestination`, `login(provider:providerToken:) -> LoginOutcome`, `signup(_:) -> LaunchDestination` |
| `LaunchDestination` | `login`, `familyStart`, `main` |
| `AppError` | architecture.md의 7개(conflict, cooldown, forbidden, notFound, unauthorized, offline, server)와 `ApiError`·`URLError`의 변환 |

## AI가 정한 것
- `#12`의 공용 부품을 쓰려고 `먼저 필요`에 #12를 더했다. 부품을 이 티켓에서 따로 만들면 두 PR이 같은 파일을 만든다.
- 닉네임 오류가 여럿이면 `empty` → `invalidCharacters` → `tooLong` 순서로 하나만 보여 준다. 고칠 것을 하나씩 알려 주기 위해서다.
- 빈 오류(AC-17)는 사용자가 한 번이라도 입력한 뒤에만 보여 준다. 처음 연 화면에 빨간 글자가 있으면 안 된다(10-exceptions 0절 "형식이 틀렸을 때").
- 오류가 없을 때 칸 아래에 A2 시안의 힌트 `한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요`(회색)를 보여 준다.
- 글자 수는 줄인 값으로 센다. 서버가 줄인 값으로 길이를 판정한다(MEM-7, 백엔드 spec 15 AC-2·3).
- 아이콘 코드는 디자인의 회원 아이콘 8개 이름을 쓴다. 백엔드는 임시로 `ICON_1~3`이다. 실제 API 연결(#44)에서 맞춘다. 어긋남은 모음 티켓 #46에 적는다.
- 가입에 쓸 소셜 토큰은 메모리에만 둔다. 앱을 닫으면 사라져 MEM-3("로그인만으로는 회원이 생기지 않는다")을 지킨다.
- 소셜 로그인 취소는 `SocialLoginError.canceled`, 그 밖은 `SocialLoginError.failed`다. 로그인 API의 실패(401, 5xx, 오프라인)도 AC-9의 다이얼로그다(`features/member-login.md` "소셜 로그인 확인에 실패하면 안내를 보여 주고 다시 시작한다").
- 스플래시는 최소 시간을 두지 않는다(M13 "첫 데이터가 오면 바로 넘어감"). 1.2초(`Motion.splashMax`)는 애니메이션의 최대 길이로 본다.
- `KeychainStore`는 Security 프레임워크를 쓰므로 App 타깃에 둔다. YakCore는 Foundation만 가져온다(architecture.md 의존 방향). 위젯이 생기면 그때 공유 위치를 정한다.
- 약관 `보기`의 주소는 `YAK_TERMS_URL`, `YAK_PRIVACY_URL` 빌드 설정(Info.plist)이다. 값이 `PLACEHOLDER_`이면 누르면 아무것도 하지 않고, Release 빌드는 실패한다(`docs/credentials.md`).
- 화면 이동은 `AppFlow`(`@Observable`, `@MainActor`)가 `phase`(`splash`, `onboarding`, `familyStart`, `main`)와 시작 경로(`[OnboardingRoute]`: `terms`, `signupProfile`)를 가진다. 로그인 화면이 시작 `NavigationStack`의 뿌리다.
- 디버그 빌드는 실행 인자로 시작 상태를 정한다: `-YakSession none|member`(토큰 지움, 목 토큰 저장), `-YakSocialSignedUp YES|NO`, `-YakScreen splash|login|terms|signupProfile`(스크린샷용 바로 열기, `splash`는 넘어가지 않음). 릴리스 빌드에는 없다.
