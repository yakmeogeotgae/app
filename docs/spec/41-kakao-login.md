# Spec: 카카오 로그인 연결

- 상태: 승인
- 티켓: #41
- 관련: `policy/member.md` MEM-1 로그인 수단, MEM-3 가입 완료, `design/10-exceptions-and-copy.md` 1절·2절, 백엔드 `docs/spec/21-kakao-login.md`, `docs/credentials.md`

## 범위
- 할 것: 두 앱의 Kakao SDK 로그인, 카카오톡 공유(#33에서 넘어온 것), 앱 키를 넣는 설정
- 안 할 것: 서버 HTTP 호출(#44), Apple 로그인(#42)
- 화면의 모양과 문구는 바꾸지 않는다.

## 수용 기준
두 앱에 똑같이 적용한다. "앱 키가 있다"는 키가 비었거나 `PLACEHOLDER_`로 시작하지 않는다는 뜻이다.

| 번호 | 조건 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 앱 키가 있고 카카오톡이 있는 기기에서 `카카오로 시작하기`를 누른다 | 앱은 카카오톡으로 로그인하고 카카오 액세스 토큰을 `ApiClient.login`에 넘긴다 | MEM-1, 백엔드 spec 21 |
| AC-2 | 카카오톡이 없거나 카카오톡 로그인이 취소가 아닌 이유로 실패한다 | 앱은 카카오계정(웹)으로 로그인한다 | MEM-1 |
| AC-3 | 사용자가 로그인을 취소한다 | 앱은 아무것도 보여 주지 않고 로그인 화면에 머문다 | 10-exceptions 1절 |
| AC-4 | SDK가 취소가 아닌 오류를 준다 | 앱은 `로그인하지 못했어요` 다이얼로그를 보여 준다 | 10-exceptions 1절 |
| AC-5 | 앱이 카카오 토큰을 받았다 | 앱은 SDK가 기기에 저장한 카카오 토큰을 바로 지운다 | ADR-0010 |
| AC-6 | 디버그 빌드에 앱 키가 없다 | 앱은 지금처럼 목 소셜 로그인을 쓴다 | `docs/credentials.md` |
| AC-7 | Release 빌드에 앱 키가 없다 | 빌드가 실패한다 | `docs/credentials.md` |
| AC-8 | 앱 키가 있고 카카오톡이 있는 기기에서 `카카오톡으로 보내기`를 누른다 | 앱은 카카오톡 공유로 지금과 같은 메시지를 보낸다 | 10-exceptions 2절 |
| AC-9 | 앱 키가 없거나 카카오톡이 없거나 카카오톡 공유가 실패한다 | 앱은 시스템 공유 시트를 연다 | 10-exceptions 2절 |

## AI가 정한 것
- 티켓의 "백엔드 카카오 로그인 API 연결"은 #44로 옮긴다. 백엔드 주소가 아직 없고 `LiveApiClient`가 없다. 로그인만 실제 서버로 보내면 나머지 목 API와 토큰이 맞지 않는다. 앱은 `ApiClient.login(provider:providerToken:)`까지 연결한다.
- 완료 조건 "실기기에서 카카오 로그인이 된다"는 앱 키가 생긴 뒤에 확인한다(사람이 2026-12-06에 정한 임시 값 진행).
- 앱 키는 iOS `Secrets.xcconfig`의 `KAKAO_NATIVE_APP_KEY`, Android `secrets.properties`의 `kakao.nativeAppKey`(CI는 환경 변수 `KAKAO_NATIVE_APP_KEY`)에 둔다.
- Apple 로그인은 디버그 빌드에서 #42까지 목을 쓴다.
