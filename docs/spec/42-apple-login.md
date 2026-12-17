# Spec: Apple 로그인 연결

- 상태: 승인
- 티켓: #42
- 관련: `policy/member.md` MEM-1 로그인 수단, MEM-12 이메일, MEM-14 회원 탈퇴, `design/10-exceptions-and-copy.md` 1절, 백엔드 `docs/spec/19-apple-signup-login.md`, `docs/spec/68-apple-token-revoke.md`, `docs/spec/41-kakao-login.md`

## 목표
`Apple로 시작하기`가 실제 Apple 로그인을 한다. iOS에서 Apple 회원이 탈퇴하면 서버가 Apple 토큰을 해지할 값을 보낸다.

## 범위
- 할 것: iOS AuthenticationServices 로그인, Android Custom Tabs의 Apple 웹 로그인, iOS 탈퇴 요청의 Apple 값, 설정 값
- 안 할 것:
  - 서버 HTTP 호출(#44). 앱은 `ApiClient`까지 연결한다.
  - 백엔드의 Android 콜백. 백엔드에 아직 없다. 생기기 전에는 Android의 실제 로그인이 끝나지 않는다.
  - nonce. 백엔드가 확인하지 않는다(백엔드 spec 19).
  - Android 탈퇴의 Apple 값. 백엔드가 웹 로그인의 인가 코드를 교환하지 못해(백엔드 spec 68) Apple 계정에 앱 연결이 남는다.
  - 가입 화면에 오래 머물러 Apple ID 토큰이 만료된 경우. 가입 요청이 실패하고 지금의 실패 안내가 보인다.
  - Android에서 Custom Tab을 최소화한 경우. 앱은 취소로 본다.
  - Android에서 로그인 중에 앱 프로세스가 끝난 경우. 앱은 돌아온 값을 버리고 사용자는 다시 로그인한다.
- 화면의 모양과 문구는 바꾸지 않는다.

## 수용 기준
"설정이 있다"는 iOS는 `DEVELOPMENT_TEAM`이, Android는 `apple.serviceId`와 `apple.redirectUrl`이 비었거나 `PLACEHOLDER_`로 시작하지 않는다는 뜻이다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 설정이 있고 `Apple로 시작하기`를 눌러 Apple 로그인을 마친다 | 앱은 Apple ID 토큰을 `ApiClient.login(provider: APPLE)`에 넘긴다. 이름과 이메일은 요청하지 않는다 | MEM-1, MEM-12, 백엔드 spec 19 |
| AC-2 | 사용자가 Apple 로그인을 취소한다(Android는 결과 없이 탭을 닫는 것, iOS는 `.unknown` 오류 포함) | 앱은 아무것도 보여 주지 않고 로그인 화면에 머문다 | 10-exceptions 1절 |
| AC-3 | Apple 로그인이 취소가 아닌 이유로 실패한다(ID 토큰이 없는 것 포함) | `로그인하지 못했어요` 다이얼로그(Apple) | 10-exceptions 1절 |
| AC-4 | 디버그 빌드에 설정이 없거나 시작 인자를 준 실행이다 | 목 Apple 로그인을 쓴다 | `docs/credentials.md` |
| AC-5 | Release 빌드에 설정이 없다 | 빌드가 실패한다 | `docs/credentials.md` |
| AC-6 | [Android] 돌아온 `state`가 보낸 값과 다르거나, 기다리는 로그인이 없다 | 앱은 그 값을 버린다 | ADR-0010 |
| AC-7 | [iOS] Apple로 로그인한 회원이 `탈퇴하기`를 누른다 | 앱은 Apple 로그인을 한 번 더 하고 `authorizationCode`, `identityToken`을 탈퇴 요청에 담는다. 카카오 회원은 담지 않는다 | MEM-14, 백엔드 spec 68 |
| AC-8 | [iOS] AC-7의 Apple 로그인을 사용자가 취소한다 | 탈퇴하지 않고 화면에 머문다 | MEM-14 |
| AC-9 | [iOS] AC-7의 Apple 로그인이 취소가 아닌 이유로 실패한다 | 두 값 없이 탈퇴한다 | MEM-14, 백엔드 spec 68 |
| AC-10 | [iOS] AC-7의 탈퇴 요청이 실패해 `다시 시도`를 누른다 | Apple 로그인을 다시 하지 않고 같은 값을 보낸다 | `.claude/rules/ios.md` |
| AC-11 | [iOS] 앱을 다시 설치해 토큰만 남고 로그인 수단이 없다 | 토큰을 지우고 로그인 화면으로 간다 | AC-7 |

## 데이터와 API
- `AppleCredential`(iOS `YakCore`): `authorizationCode`, `identityToken`. `ApiClient.withdraw(nextLeaders:apple:)`의 `apple`은 없어도 된다.
- Android 인가 요청: `https://appleid.apple.com/auth/authorize`에 `client_id`(Services ID), `redirect_uri`, `response_type=code id_token`, `response_mode=form_post`, `state`. `scope`는 보내지 않는다.
- 백엔드 콜백(`redirect_uri`)에 바라는 것: Apple이 POST한 `id_token`, `state`, `error`를 `intent://apple-callback?...#Intent;scheme=yakmeogeotgae;package=app.yakmeogeotgae;end`의 query로 돌려보낸다. `package`를 정해 다른 앱이 값을 받지 않는다.
- 설정: Android `secrets.properties`의 `apple.serviceId`, `apple.redirectUrl`(CI는 환경 변수 `APPLE_SERVICE_ID`, `APPLE_REDIRECT_URL`).

## AI가 정한 것
- 콜백의 모양(위)은 백엔드에 계약이 없어 앱이 정했다.
- AC-2의 `.unknown`: 창을 닫아도 이 오류가 오는 기기가 있어, 탈퇴가 되돌릴 수 없게 진행되지 않게 취소로 본다.
- AC-8, AC-9: 탈퇴는 되돌리지 못해 취소하면 멈추고, 해지 실패는 탈퇴를 막지 않는다(백엔드 spec 68과 같다).
