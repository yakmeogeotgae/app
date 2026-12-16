# Spec: Android 얼럿, 예외, 빈 상태, 알림 권한

- 상태: 승인
- 티켓: #39
- 관련: [iOS spec #37](37-ios-alerts-empty-states.md), `design/10-exceptions-and-copy.md` 6~8절, `policy/notification.md` NOTI-8·9·14, `docs/04-native-spec.md` 9절, 화면 Z6~Z7

## 목표
iOS #37의 예외, 빈 상태, 알림 권한 안내를 Android에 같은 이름, 동작, 문구로 옮긴다.

## 범위
- 할 것: 아래 수용 기준
- 안 할 것: M 보드 모션, 푸시 연결(#43 짝), 실제 API 연결
- 먼저 필요: #37, #28, #30, #32, #36

## 수용 기준
spec #37의 AC-1~AC-13을 Android에 그대로 적용한다. 번호와 근거도 같다. 플랫폼이 달라 다르게 적용하는 것은 아래뿐이다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-7 | Android 13 이상에서 처음 처방을 걸었고 알림 권한을 묻기 전이다 | Z6c 시트. `알림 받기`를 누른 뒤에 `POST_NOTIFICATIONS` 창을 연다 | 티켓, `android/CLAUDE.md` |
| AC-7a | Android 12 이하이다 | 권한 창이 없어 시트를 띄우지 않는다 | Android 플랫폼 |
| AC-8 | 앱의 알림이 꺼져 있다(거절했거나 설정에서 껐다) | 하루에 한 번 `알림이 꺼져 있어요`. `설정 열기`는 이 앱의 알림 설정을 연다 | NOTI-14 |
| AC-12 | 디버그 빌드에서 인텐트 `yakSituation <이름>`으로 열거나 갤러리 `상황` 쪽에서 고른다 | #37 AC-12의 상황이 목 API로 일어난다 | 티켓, 05 9단계 |

## 데이터와 API
| 함수 | 결과 | 비고 |
|---|---|---|
| `ApiClient.appNotice()` | `AppNotice(minimumVersion?, termsChangesOn?)` | iOS와 같은 이름과 필드 |
| `ApiClient.sessionExpiry` | 로그인 만료를 알리는 `SessionExpiry` | 실제 클라이언트는 #44에서 알린다 |

## AI가 정한 것
- 스토어 주소는 `BuildConfig.STORE_URL`이다. 임시 값이면 아무것도 열지 않는다(`docs/credentials.md`).
- 알림 권한 상태는 `notDetermined`(13 이상이고 권한이 없고 시트에서 묻기 전), `denied`(알림이 꺼짐. 13 이상에서 켜진 적이 있거나 권한 창을 띄운 뒤), `authorized`다. 시트를 `나중에`로 닫은 기기는 `notDetermined`로 남아 `알림이 꺼져 있어요`를 띄우지 않는다. iOS와 같다.
- 이 기기에서 보여 준 안내(`AlertStore`)는 설정 DataStore에 둔다.
- 나머지는 spec #37의 "AI가 정한 것"과 같다.
