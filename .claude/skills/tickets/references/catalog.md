# 처음 등록할 에픽과 티켓

에픽은 `docs/05-prompts.md`의 단계다. 티켓의 내용은 그 단계의 프롬프트와 `docs/04-native-spec.md` 5절의 화면이다. `(iOS 짝)`은 같은 에픽의 같은 번호 iOS 티켓에 의존한다는 뜻이다.

| 에픽 | 티켓 제목 | 플랫폼 | 화면·내용 | 의존 |
|---|---|---|---|---|
| 0 초기 설정 | `ci: 초기 설정 (CI, 검사, 브랜치 보호)` | both | `.github/workflows/ci.yml`이 프로젝트 없이도 통과, 브랜치 보호 필수 검사 4개 | 없음 |
| 1 세팅 | `feat: iOS 프로젝트, 토큰, 글꼴, 탭 뼈대` | ios | XcodeGen, YakKit(YakDesign, YakCore), dev-kit 복사, AppIcon, AppTabBar 4개, SwiftFormat 설정 | 초기 설정 |
| | `feat: iOS 공용 부품과 갤러리` | ios | 14-components.md 1~9절, 갤러리(디버그), DoseRow 상태 7개, Z 보드 비교 | 앞 티켓 |
| | `feat: Android 프로젝트, 토큰, 글꼴, 탭 뼈대` | android | Gradle 모듈 4개, 버전 카탈로그, Hilt, ktlint, dev-kit 복사, 적응형 아이콘 | (iOS 짝) |
| | `feat: Android 공용 부품과 갤러리` | android | 부품, 갤러리, @Preview 화이트·다크 | (iOS 짝), 앞 티켓 |
| 2 도메인과 목 API | `feat: iOS 모델, TimeRules, Josa, 목 API` | ios | 명세 7·9절, `shared/time-rules-cases.json` 테스트, 목 데이터(콩이네), 409·429·403 | 1 세팅 iOS |
| | `feat: Android 모델, TimeRules, Josa, 목 API` | android | 같은 사례, 같은 목 값 | (iOS 짝) |
| 3 시작하기 | `feat: iOS 스플래시, 로그인, 약관, 가입` | ios | H1, App-1, A1, A2 | 2 iOS |
| | `feat: iOS 가족 시작, 만들기, 참여, 바꾸기` | ios | B1, B4, B3, B2(FAM-21 잠금), B5, B6, B7, 마지막 가족 저장 | 앞 티켓 |
| | `feat: Android 스플래시, 로그인, 약관, 가입` | android | | (iOS 짝) |
| | `feat: Android 가족 시작, 만들기, 참여, 바꾸기` | android | DataStore | (iOS 짝) |
| 4 오늘 | `feat: iOS 오늘 목록과 먹였어요` | ios | App-2, C1, H5, H2, H4, DoneFold, 되돌리기 토스트, M1~M3·M7·M8, 다시 불러오기 | 3 iOS |
| | `feat: iOS 복용 시트, 시각 고르기, 건너뛰기, 상세, 동시 기록` | ios | R0, R1, R2, R3, App-6(409, M4) | 앞 티켓 |
| | `feat: Android 오늘 목록과 먹였어요` | android | | (iOS 짝) |
| | `feat: Android 복용 시트, 시각 고르기, 건너뛰기, 상세, 동시 기록` | android | AppSheet | (iOS 짝) |
| 5 약 탭 | `feat: iOS 약 목록, 등록, 상세` | ios | D1, App-3, D2(RX-22) | 4 iOS |
| | `feat: iOS 처방 걸기와 수정` | ios | D5, D5-PrescribeToday, D6, Z2 | 앞 티켓 |
| | `feat: Android 약 목록, 등록, 상세` | android | | (iOS 짝) |
| | `feat: Android 처방 걸기와 수정` | android | 직접 만든 시각 휠 | (iOS 짝) |
| 6 잔소리 | `feat: iOS 잔소리` | ios | C2, H3, M6 | 4 iOS |
| | `feat: Android 잔소리` | android | | (iOS 짝) |
| 7 기록 | `feat: iOS 기록 달력` | ios | App-4, App-4-HistoryPet (DOSE-10, PET-10) | 4 iOS |
| | `feat: Android 기록 달력` | android | LazyVerticalGrid | (iOS 짝) |
| 8 가족과 설정 | `feat: iOS 가족 탭, 구성원, 반려동물` | ios | App-5 3종, G9, G8, G3, G7, 초대 코드, Z3 | 3 iOS |
| | `feat: iOS 설정, 내 프로필, 탈퇴` | ios | G1, G4, G5, G6 | 앞 티켓 |
| | `feat: Android 가족 탭, 구성원, 반려동물` | android | | (iOS 짝) |
| | `feat: Android 설정, 내 프로필, 탈퇴` | android | ACTION_APP_NOTIFICATION_SETTINGS | (iOS 짝) |
| 9 예외와 모션 | `feat: iOS 얼럿, 예외, 빈 상태, 알림 권한` | ios | Z1~Z8, 오프라인, 401·403·404·409, 강제 업데이트, Z6c·Z6d, 디버그 메뉴 | 4~8 iOS |
| | `feat: iOS 모션 다듬기` | ios | M1~M13, 동작 줄이기 | 앞 티켓 |
| | `feat: Android 얼럿, 예외, 빈 상태, 알림 권한` | android | POST_NOTIFICATIONS | (iOS 짝) |
| | `feat: Android 모션 다듬기` | android | 애니메이션 끄기 확인 | (iOS 짝) |
| 10 실제 연결 (임시 키로 진행, 배포만 `needs-human`) | `feat: 카카오 로그인 연결` | both | Kakao SDK, 앱 키 필요 | 9 |
| | `feat: Apple 로그인 연결` | both | Apple Developer, Services ID 필요 | 9 |
| | `feat: FCM 푸시 연결` | both | Firebase 프로젝트, APNs 키 필요 | 9 |
| | `feat: 실제 API 연결` | both | `shared/openapi.yaml` 필요 | 9 |
| | `build: TestFlight와 Play 내부 테스트 준비` | both | 서명, 업로드, ADR-0012 승인 | 위 넷 |

## 에픽 본문
```markdown
## 개요
docs/05-prompts.md "N단계. 이름"

## 하위 티켓
(GitHub 하위 이슈로 붙인다)
```
