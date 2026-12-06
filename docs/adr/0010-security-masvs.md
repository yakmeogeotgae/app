# ADR-0010: 보안은 OWASP MASVS 2.x를 기준으로 하고 플랫폼 보안 저장소를 쓴다

- 상태: 승인

## 상황
앱은 로그인 토큰, 가족 구성원의 닉네임, 반려동물의 투약 기록을 다룬다. 사람의 보안 리뷰가 없어 기준이 문서로 있어야 한다.

## 결정
- 보안 리뷰어(`.claude/agents/security-reviewer.md`)가 MASVS 2.x의 STORAGE, CRYPTO, AUTH, NETWORK, PLATFORM, CODE, PRIVACY 그룹을 diff에 대어 본다.
- 토큰은 iOS Keychain(`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, 접근 그룹), Android Keystore 키로 암호화한 DataStore에 둔다.
- 앱 안에 서버 비밀 값을 두지 않는다. 카카오 네이티브 앱 키처럼 공개를 전제한 값만 빌드 설정에 둔다.
- HTTPS만 쓴다. 인증서 고정(pinning)은 지금 하지 않는다.
- 비밀 값은 pre-commit 훅과 CI의 gitleaks가 커밋 전에 막는다.

## 이유
- OWASP Mobile Application Security Cheat Sheet와 Android 보안 가이드는 플랫폼 보안 저장소(Keychain, Keystore)와 하드코딩한 비밀 값 금지를 권한다.
- Android 백업은 앱 데이터를 기기 밖으로 옮긴다. 토큰 파일은 백업에서 빼야 한다.
- 인증서 고정은 인증서를 바꿀 때 앱 업데이트가 필요하다. 모바일 앱은 배포를 되돌릴 수 없어(뱅크샐러드) 잘못된 고정은 모든 사용자의 로그인을 막는다.

## 근거 자료
- OWASP MASVS: https://mas.owasp.org/MASVS/
- OWASP Mobile Application Security Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Mobile_Application_Security_Cheat_Sheet.html
- Android, 하드코딩된 암호화 보안 비밀: https://developer.android.com/privacy-and-security/risks/hardcoded-cryptographic-secrets?hl=ko
- Android, MASVS-STORAGE 백업 유출: https://developer.android.com/privacy-and-security/risks/backup-leaks?hl=ko
- 뱅크샐러드, 모바일 앱을 안정적으로 배포하는 방법: https://blog.banksalad.com/tech/how-banksalad-safely-deploys-mobile-app/

## 버린 대안
- `UserDefaults`, `SharedPreferences`에 토큰: 기기 백업과 루팅 기기에서 그대로 읽힌다.
- 인증서 고정: 위 이유.

## 다시 볼 때
- 결제나 건강 정보처럼 민감도가 높은 데이터가 생길 때 (인증서 고정, 기기 무결성 검사 검토)
