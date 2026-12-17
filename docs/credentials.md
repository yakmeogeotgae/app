# 외부 키와 계정

앱이 쓰는 외부 키와 계정의 목록이다. 값은 여기 적지 않는다. 사람이 키를 발급하면 "넣는 곳"에 넣고 상태를 `실제`로 바꾼다.

- AI는 키가 없어도 임시 값으로 개발을 **반드시** 이어 가야 한다. 임시 값으로 빌드와 테스트가 통과해야 한다(사람이 2026-12-06에 정함).
- AI는 임시 값을 쓰는 곳을 만들면 이 표에 **반드시** 한 줄 더해야 한다.
- AI는 실제 키의 값을 저장소, 이슈, PR, 로그에 **절대** 남겨서는 안 된다. 실제 값은 저장소 밖의 파일과 GitHub Secrets에만 둔다.
- 임시 값은 `PLACEHOLDER_`로 시작한다. 릴리스 빌드는 임시 값이 남아 있으면 **반드시** 실패해야 한다.

| 이름 | 쓰는 곳 | 발급하는 곳 | 넣는 곳 | 비용 | 상태 |
|---|---|---|---|---|---|
| 카카오 네이티브 앱 키 | 두 앱의 카카오 로그인 | Kakao Developers 앱 설정 | iOS `ios/Config/Secrets.xcconfig` `KAKAO_NATIVE_APP_KEY`, Android `android/secrets.properties` `kakao.nativeAppKey` (둘 다 Git 밖), CI는 Secrets `KAKAO_NATIVE_APP_KEY`. Kakao Developers에 iOS 번들 ID와 Android 패키지 이름·키 해시를 등록하고 카카오 로그인을 켠다. 임시 값이면 Debug는 목 로그인을 쓰고 Release는 실패한다 | 무료 | 아직 없음 |
| Apple Developer Team ID | iOS 서명, Sign in with Apple, App Group, Keychain 접근 그룹 | Apple Developer Program (연 99달러) | `ios/Config/Secrets.xcconfig` `DEVELOPMENT_TEAM`. 비었으면 Debug는 목 Apple 로그인을 쓰고 Release는 실패한다. App ID `app.yakmeogeotgae`에 Sign in with Apple을 켠다 | 유료 | 아직 없음 |
| Sign in with Apple Services ID와 콜백 주소 | Android의 Apple 웹 로그인 | Apple Developer, 백엔드 배포 | Android `android/secrets.properties` `apple.serviceId`, `apple.redirectUrl` (CI는 `APPLE_SERVICE_ID`, `APPLE_REDIRECT_URL`), 백엔드 `APPLE_CLIENT_IDS`. 콜백의 모양은 `docs/spec/42-apple-login.md`다. 백엔드에 콜백이 아직 없다. 임시 값이면 Debug는 목 로그인을 쓰고 릴리스 꾸러미는 실패한다 | Apple Developer에 포함 | 아직 없음 |
| Firebase iOS 설정 (`GoogleService-Info.plist`) | iOS 푸시 | Firebase 콘솔 | `ios/App/Resources/` (Git 밖). 넣은 뒤 `xcodegen generate`. 번들 ID `app.yakmeogeotgae`로 앱을 등록한다. 없으면 Debug는 FCM만 끄고 Release는 실패한다 | 무료 | 아직 없음 |
| Firebase Android 설정 (`google-services.json`) | Android 푸시 | Firebase 콘솔 | `android/app/` (Git 밖). 패키지 `app.yakmeogeotgae`로 앱을 등록한다. 없으면 디버그는 FCM만 끄고 릴리스 꾸러미는 실패한다 | 무료 | 아직 없음 |
| APNs 인증 키 (`.p8`) | FCM이 iOS로 보내는 푸시 | Apple Developer | Firebase 콘솔에 올림. App ID `app.yakmeogeotgae`에 Push Notifications를 켠다. 앱의 `aps-environment`는 `project.yml`에 있다 | Apple Developer에 포함 | 아직 없음 |
| 이용약관·개인정보 처리방침 주소 | 두 앱 약관 화면의 `보기`(A1-Terms) | 약관 문서를 올린 곳 (출시 전, 기획이 정하지 않음) | `ios/Config/Base.xcconfig` `YAK_TERMS_URL`, `YAK_PRIVACY_URL` (`https:/$()/호스트/경로`로 적는다. `//`는 xcconfig의 주석이다), Android `android/gradle.properties` `yak.termsUrl`, `yak.privacyUrl` | 무료 | 아직 없음 |
| 앱 스토어 주소 | 강제 업데이트의 `업데이트하기`. 임시 값이면 아무것도 열지 않는다 | App Store Connect와 Play Console에 앱을 만든 뒤 (#45) | `ios/Config/Base.xcconfig` `YAK_STORE_URL`, Android `android/gradle.properties` `yak.storeUrl` | 무료 | 아직 없음 |
| 백엔드 주소 (`/v1`을 뺀 https 주소) | 실제 API. 임시 값이면 Debug는 목 API를 쓰고 Release 빌드가 실패한다(목 API로 내보내지 않음) | 백엔드 배포 | `ios/Config/Base.xcconfig` `API_BASE_URL`, Android `android/gradle.properties` `yak.apiBaseUrl` (임시 값이면 `assembleRelease`, `bundleRelease`가 실패한다) | | 아직 없음 |
| Android 업로드 키스토어 | Play 업로드 서명 | 직접 만듦 (`keytool`) | Git 밖, CI는 Secrets | 무료 | 아직 없음 |
| Google Play Console 계정 | Android 배포 | Google Play Console (1회 25달러) | | 유료 | 아직 없음 |

## 사람이 할 일
에픽 10을 끝까지 하려면 사람이 아래를 해야 한다. 그 전까지 에픽 10의 티켓은 임시 값으로 연결 코드까지만 하고 병합한다.

1. Apple Developer Program 가입 (유료)
2. Google Play Console 가입 (유료)
3. Kakao Developers와 Firebase 프로젝트 만들기 (무료). 가입만 해 두면 키 발급과 등록은 AI가 안내를 따라 한다.
