# Spec: FCM 푸시 연결

- 상태: 승인
- 티켓: #43
- 관련: `policy/notification.md` NOTI-7 여러 가족의 알림, NOTI-8 로그인 상태와 알림, NOTI-15 알림을 받는 기기, NOTI-18 받은 잔소리, `design/10-exceptions-and-copy.md` 6절 "푸시 문구", 백엔드 `docs/spec/193-device-token-register.md`, `194-completion-notification.md`, `195-missed-dose-notification.md`, `196-nudge-send.md`

## 목표
두 앱이 FCM 푸시를 받고, 누르면 그 가족의 화면을 연다.

## 범위
- 할 것: Firebase Messaging 연결, 기기 토큰 등록과 끊기, 푸시를 눌러 화면 열기, iOS APNs 설정, Android 알림 채널
- 안 할 것:
  - 서버 HTTP 호출(#44). 앱은 `ApiClient`까지 연결한다.
  - Firebase 프로젝트 만들기와 APNs 키 등록. 사람의 계정이 필요하다(`docs/credentials.md`).
  - 백엔드가 아직 보내지 않는 알림(건너뜀, 취소, 새 구성원, 약관 변경)의 전용 화면
  - 잠금 화면의 버튼(NOTI-18). 알림 문구는 서버가 만든다.

## 수용 기준
"푸시"의 데이터는 `type`, `familyId`, `scheduledAt`, `doseId`다(백엔드 spec 194~196). 값은 모두 문자열이다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 로그인한 상태로 앱을 열거나, 로그인·가입을 마치거나, FCM 토큰이 바뀐다 | 앱은 리프레시 토큰과 FCM 토큰을 `ApiClient.registerDeviceToken`에 넘긴다. 실패는 화면에 보이지 않는다 | 백엔드 spec 193, NOTI-15 |
| AC-2 | 로그아웃하거나 탈퇴한다 | 앱은 이 기기의 FCM 토큰을 지운다 | NOTI-8, 티켓 댓글(#34) |
| AC-3 | 로그인이 만료된다 | 앱은 FCM 토큰을 지우지 않는다 | NOTI-8 |
| AC-4 | 푸시를 누른다 | 앱은 먼저 `familyId`의 가족으로 바꾸고 오늘 탭을 연다. 마지막으로 본 가족도 바뀐다 | 10-exceptions 6절, NOTI-7 |
| AC-5 | `DOSE_DUE`(복용 여러 개), `DOSE_MISSED`를 누른다 | 오늘 화면이 `scheduledAt`의 시각 묶음으로 스크롤한다 | 10-exceptions 6절 |
| AC-6 | `doseId`가 있는 `DOSE_DUE`, `NUDGE`를 누른다 | 그 복용의 메뉴(R0)를 연다 | 10-exceptions 6절, NOTI-18 |
| AC-7 | AC-6의 복용이 이미 처리됐다 | 오늘 화면을 열고 `이미 {닉네임}가 기록했어요` 토스트를 보인다 | 10-exceptions 6절 |
| AC-8 | `DOSE_GIVEN`이나 모르는 `type`을 누른다 | 오늘 화면을 연다 | 10-exceptions 6절 |
| AC-9 | `familyId`가 없거나 속하지 않은 가족이다 | 화면을 바꾸지 않는다 | ADR-0010 |
| AC-10 | 앱이 꺼져 있거나 로그인이 만료된 채 푸시를 누른다 | 탭 화면에 들어간 뒤 AC-4~AC-9를 한다 | NOTI-8 |
| AC-11 | 앱이 앞에 있는데 푸시가 온다 | 시스템 알림으로 보인다 | NOTI-1 |
| AC-12 | Debug 빌드에 Firebase 설정 파일이 없다 | 빌드와 실행이 되고 FCM만 끈다 | `docs/credentials.md` |
| AC-13 | Release 빌드에 Firebase 설정 파일이 없다 | 빌드가 실패한다 | `docs/credentials.md` |

## 데이터와 API
- `ApiClient.registerDeviceToken(refreshToken, deviceToken)`: `PUT /v1/device-token`.
- 설정 파일: iOS `ios/App/Resources/GoogleService-Info.plist`, Android `android/app/google-services.json` (둘 다 Git 밖).

## AI가 정한 것
- AC-2: 서버는 로그아웃 요청으로 등록을 지운다. 요청이 서버에 닿지 않는 경우를 위해 앱이 FCM 토큰도 지운다.
- AC-7: 내가 기록한 복용도 같은 토스트를 보인다.
- AC-5: 다 챙겨 접힌 묶음과 오늘 목록에 없는 복용은 오늘 화면만 연다.
- Android 알림 채널은 하나이고 이름은 앱 이름이다.
