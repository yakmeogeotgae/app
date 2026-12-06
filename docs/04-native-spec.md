# 약먹었개 네이티브 개발 명세서 (Claude Code용, v3 · 2026-12-06)

iOS는 **Swift + SwiftUI**, Android는 **Kotlin + Jetpack Compose**로 따로 만들어요(2026-12-06 결정). 나중에 위젯, 갤럭시 워치, Apple Watch를 붙이기 쉽게 하려는 선택이에요.

이 문서를 저장소의 `docs/`에 두고, 저장소 맨 위에서 Claude Code를 열어 05-prompts.md 순서대로 진행해요.

- **규칙의 원천은 위키 정책서예요**: https://yakmeogeotgae.github.io/wiki/ . 이 문서와 위키가 다르면 위키를 따라요. 정책 ID(DOSE-5, NOTI-16 같은)는 위키에서 찾아요.
- 화면 모양: `design/screens/`의 PNG예요. 파일 이름의 화면 ID가 아래 5절과 같아요. 다크 모드는 `design/screens/dark/`에 있어요.
- 예외와 문구: `design/10-exceptions-and-copy.md`. 다이얼로그, 토스트, 입력 오류, 빈 상태, 푸시 문구가 모두 여기 있어요.
- 디자인 토큰: `design/DESIGN.md`, 부품: `design/14-components.md`, 모션: `design/12-motion-and-interactions.md`와 `design/motion/`
- 토큰 코드와 그림: `dev-kit/` (그대로 복사해서 써요. 3·4절)
- 디자인 캔버스(참고): https://claude.ai/artifact/4hhsWukCzLXf5Jzq58GYPY

## 0. MVP 범위

- **포함 (위키 에픽 1~6)**: 회원과 로그인, 가족, 반려동물, 약과 처방, 복용, 알림
- **제외**: 건강 기록, 사료·간식, 재고·재구매, 병원 제출 기록(진료 리포트), 사진 올리기, 앱 안 알림 설정, 가족 나가기, 위젯·워치(11절, MVP 다음)

## 1. 앱 개요

가족이 함께 쓰는 반려동물 투약 앱이에요. 핵심은 "먹였는지 묻지 않아도 가족 모두가 같은 상태를 본다"예요.

- iOS와 Android를 각각의 네이티브 코드로 만들어요. **화면 모양과 동작은 두 앱이 똑같아요.** 다른 것은 플랫폼 기본(뒤로 가기, 공유, 권한 창)뿐이에요(14-components.md 12절).
- 로그인은 카카오와 Apple이고, 두 플랫폼 모두에서 제공해요(MEM-1).
- 백엔드는 별도로 개발 중이에요. 두 앱 모두 목(mock) 데이터로 먼저 만들고, API 계층만 바꿔 끼울 수 있게 해요.
- 한 가족 안에서도 iPhone과 Android를 섞어 써요. MVP는 두 앱이 함께 나가야 해요.

## 2. 기술 스택 (권장)

| 항목 | iOS | Android |
|---|---|---|
| 언어·UI | Swift 6, SwiftUI | Kotlin 2.x, Jetpack Compose (BOM), Material 3는 바탕으로만 |
| 최소 버전 | iOS 17 | Android 8.0 (minSdk 26), target은 최신 |
| 프로젝트 파일 | **XcodeGen** `project.yml` (Claude Code가 .pbxproj 대신 YAML을 고쳐요) | Gradle Kotlin DSL + 버전 카탈로그 `libs.versions.toml` |
| 구조 | 앱 타깃 + 로컬 Swift 패키지 `YakKit` (YakDesign, YakCore) | 모듈 `:app`, `:core:designsystem`, `:core:domain`, `:core:data` |
| 상태 | `@Observable` 뷰모델, async/await | `ViewModel` + `StateFlow`, 코루틴 |
| 화면 이동 | `NavigationStack` + 경로 enum | Navigation Compose (타입 있는 경로, kotlinx.serialization) |
| 의존성 주입 | 생성자 주입 + 환경 값 (라이브러리 없이) | Hilt |
| 네트워크·모델 | `URLSession` + `Codable` | Retrofit + OkHttp + kotlinx.serialization |
| 저장 | 토큰: Keychain (접근 그룹), 그 밖: `UserDefaults(suiteName: App Group)` | 토큰: DataStore + Keystore 암호화(Tink), 그 밖: DataStore |
| 카카오 로그인 | Kakao SDK for iOS (SPM) | Kakao SDK v2 (user) |
| Apple 로그인 | `AuthenticationServices` (Sign in with Apple) | 네이티브 SDK가 없어요. Custom Tabs로 Apple 웹 로그인 → 백엔드 콜백 (백엔드에 Services ID 필요) |
| 푸시 | FCM (firebase-ios-sdk Messaging) + `UNUserNotificationCenter` | FCM + Android 13 이상 `POST_NOTIFICATIONS` 권한 |
| 테스트 | Swift Testing(`@Test`), UI는 XCTest | JUnit, Compose UI 테스트 |
| 명령줄 확인 | `xcodegen` → `xcodebuild test` → `xcrun simctl io booted screenshot` | `./gradlew testDebugUnitTest assembleDebug` → `adb exec-out screencap -p` |

- 푸시는 두 플랫폼 모두 FCM으로 받는 것을 권해요. 백엔드가 보내는 곳이 하나가 돼요. iOS도 FCM이 APNs로 넘겨 줘요.
- 외부 라이브러리는 위 표만 써요. 달력, 휠, 시트, 토스트는 직접 만들어요(디자인을 맞추려고).

## 3. 저장소와 폴더 구조

저장소 하나(모노레포)에 두 앱과 디자인 문서를 함께 둬요. Claude Code가 iOS 코드를 보고 같은 단계를 Android로 옮기기 쉬워요. 백엔드는 따로 둬요.

```
yakmeogeotgae-app/
  CLAUDE.md                  공통 규칙
  docs/                      04-native-spec.md, 05-prompts.md
  design/                    DESIGN.md, 10-exceptions-and-copy.md, 12-motion-and-interactions.md,
                             14-components.md, screens/ (dark/), motion/
  shared/                    openapi.yaml (백엔드에서 복사), time-rules-cases.json
  dev-kit/                   이 묶음의 dev-kit 그대로 (복사 원본)
  ios/
    CLAUDE.md                iOS 규칙
    project.yml              XcodeGen
    App/                     YakmeogeotgaeApp.swift, RootView, Features/{Auth,Family,Pet,Medication,Today,History,Settings}/
    App/Resources/           Assets.xcassets (dev-kit에서), Fonts/, Info.plist
    YakKit/                  로컬 Swift 패키지
      Sources/YakDesign/     dev-kit/ios/DesignSystem + 공용 부품(Components/), Gallery
      Sources/YakCore/       Model/, API/ (ApiClient 프로토콜, LiveApiClient, MockApiClient), TimeRules.swift, Josa.swift
      Tests/YakCoreTests/
  android/
    CLAUDE.md                Android 규칙
    app/                     MainActivity, 내비게이션, feature/{auth,family,pet,medication,today,history,settings}/
    core/designsystem/       dev-kit/android/designsystem + res/drawable + res/font, 공용 부품(component/), Gallery
    core/domain/             순수 Kotlin: model/, TimeRules.kt, Josa.kt (+ 테스트)
    core/data/               api/ (ApiClient 인터페이스, Retrofit 구현, MockApiClient), repository/
```

- 두 앱의 화면 파일 이름, 뷰모델 이름, 부품 이름을 똑같이 맞춰요. 예: `TodayScreen` / `TodayViewModel` / `DoseRow`.
- `YakCore`와 `:core:domain`에는 UI 코드를 넣지 않아요. 나중에 위젯과 워치가 이걸 그대로 가져다 써요(11절).

## 4. 디자인 토큰과 그림

`dev-kit/`을 그대로 복사해요. 값은 DESIGN.md와 같고, 화면에서는 색·크기 숫자를 직접 쓰지 않아요.

| | iOS | Android |
|---|---|---|
| 토큰 코드 | `dev-kit/ios/DesignSystem/*.swift` → `YakKit/Sources/YakDesign/Tokens/` | `dev-kit/android/designsystem/*.kt` → `core/designsystem/src/main/java/.../` |
| 색 | `AppColor.accent` (시스템 모드를 따라 자동) | `YakTheme.colors.accent` (`YakTheme { }`로 감싸기) |
| 글자 | `.appFont(AppFont.listTitle)` (Dynamic Type, 고정폭 숫자 포함) | `AppType.listTitle` (sp, `tnum` 포함) |
| 글꼴 | `dev-kit/fonts/*.otf` 4개 → `App/Resources/Fonts/`, Info.plist `UIAppFonts` | 같은 파일을 `res/font/pretendard_medium.otf` 처럼 소문자로 |
| 그림 | `dev-kit/ios/Assets.xcassets` 그대로 (벡터 유지, 아이콘은 template) | `dev-kit/android/res/drawable/*.xml` 그대로 (아이콘은 검은 선, tint로 색) |
| 그림 이름 | `AppIcon.bell`, `Mascot(.happy)`, `PetIcon.dog1`, `MemberIcon.sun` | `AppIcons.bell`, `MascotMood.Happy`, `PetIcon.Dog1`, `MemberIcon.Sun` |
| 앱 아이콘 | `icon/app-icon-ios-1024.png` → AppIcon (단일 크기) | `icon/android-adaptive-*` → Image Asset Studio의 적응형 아이콘 |

- 모드: 시스템 모드를 따라요. 앱 안에서 모드를 바꾸는 설정은 MVP에 두지 않아요.
- Android는 edge-to-edge(상태 바 뒤까지 그림)로 하고, 상태 바 글자 색을 page 색에 맞춰요. 오늘 화면 화이트 모드는 코랄 위라 흰 글자예요.
- 회원 아바타 8개, 반려동물 아바타 8개(강아지 4, 고양이 4), 탈퇴한 회원은 점선 테두리의 빈 원이에요.
- 마스코트 표정 5개(happy, cheer, sleep, sad, worry), 코랄 위에서는 `_sticker`. 발도장은 완료 효과(M3b)에만 써요.
- 부품 이름표는 **14-components.md 12절**이에요. 두 앱이 같은 이름을 써요.

## 5. 화면 목록 (화면 ID = PNG 이름)

### 에픽 1. 시작하기와 회원

- `H1-Splash`: 로그인 상태를 확인하고 이동해요.
- `App-1-Login`: 카카오로 시작하기와 Apple로 시작하기가 있어요.
- `A1-Terms`: 모두 동의, [필수] 이용약관, [필수] 개인정보, [필수] 만 14세 이상이에요(MEM-13).
- `A2-SignupProfile`: 아이콘 8개 중 하나를 고르고 닉네임을 정해요(MEM-7, 8). 여기까지 마쳐야 회원이 생겨요(MEM-3).

### 에픽 2. 가족과 반려동물 등록

- `B1-FamilyStart`: 새 가족 만들기, 초대 코드로 참여하기가 있어요. 오른쪽 위 설정은 FAM-19를 따라요.
- `B4-FamilyName`: 가족 이름을 정해요(FAM-10).
- `B3-PetRegister`: 종류(강아지/고양이), 아이콘, 이름을 정해요(PET-3, 4, 8). `나중에 할게요`로 건너뛸 수 있어요(PET-11).
- `B2-JoinCode`:
  - 6칸에 코드를 넣고, 6자리가 차면 바로 확인해요. 대소문자는 구분하지 않아요(FAM-11).
  - 오류와 잠금은 FAM-21을 따라요.
- `B5-JoinConfirm`: 가족 이름을 보여 주고 확인받아요(FAM-13).
- `B6-Kicked`: 내보내진 사람이 앱을 열면 보여 줘요(NOTI-6).
- `B7-FamilySwitch`: 가족 이름을 누르면 시트가 열려요. 가족 목록, 새 가족, 코드로 참여가 있어요(FAM-3).

### 에픽 5. 오늘 (복용)

- `App-2-Home`: 오늘 화면이에요.
  - 머리 영역: 가족 이름(누르면 바꾸기), 날짜, `오늘 3/6 챙겼어요`, 진행바, 마스코트
  - 아래 목록: 시각별로 묶고, 다 챙긴 시각은 한 줄로 접어요.
- `C1-HomeMissed`: 놓침 배너를 띄워요. 놓친 줄에도 먹였어요 버튼을 둬요(DOSE-5, 14).
- `H5-LateNight`: 밤 11시 뒤에는 `내일 새벽` 구역을 보여 줘요(DOSE-12).
- `R0-DoseActions`: 줄을 누르면 열리는 시트예요. 먹였어요, 먹인 시각 고르기, 건너뛰기, 잔소리하기, 상세가 있어요.
- `H2-DoseDone`: 먹였어요를 누른 직후예요. 줄이 먹임으로 바뀌고, 토스트에 되돌리기가 나와요.
- `R1-RecordTime`: 실제 먹인 시각을 골라요. 범위는 예정 1시간 전부터 지금까지예요(DOSE-13).
- `R2-Skip`: 건너뛰기예요. 빠른 사유 칩과 사유 입력(0/200)이 있어요(DOSE-15).
- `R3-DoseDetail`: 복용 상세예요.
  - 먹인 시각, 기록한 시각, 기록한 사람을 보여 줘요.
  - 기록 이력에는 취소됨도 남아요(DOSE-7).
  - 내 기록만 취소할 수 있어요.
- `App-6-AlreadyGiven`, `App-6-AlreadySkipped`: 동시에 기록했을 때 나중에 누른 사람에게 보여 줘요(DOSE-3, 4).
- `C2-NudgeSheet`: 잔소리를 보내요(NOTI-4, 16, 17).
  - 받는 사람은 나를 뺀 구성원 중에서 여러 명 고를 수 있어요. 대기 중인 사람은 회색으로 남은 분을 보여 줘요.
  - 문구는 준비된 칩이나 직접 쓰기(0/100)예요.
- `H3-NudgeCooldown`: 일부에게만 보냈을 때 띄우는 토스트예요.
- `C3-NudgeReceived`: 잠금 화면 알림 예시예요. 알림에 버튼이 없어요(NOTI-18).
- `H4-AllDone`: 오늘 약을 다 챙긴 화면이에요.

### 기록 탭 (DOSE-10)

- `App-4-History`: 월 달력이에요.
  - 반려동물 칩으로 걸러 봐요. 기본은 전체예요.
  - 날짜마다 표시는 하나예요. 모두 챙긴 날은 초록 체크, 놓친 약이 있는 날은 빨강 !예요.
  - 날짜를 고르면 그날 목록을 보여 줘요.
- `App-4-HistoryPet`: 한 마리만 볼 때예요. 늦은 기록과 탈퇴한 회원의 기록이 어떻게 보이는지 담았어요.

### 에픽 4. 약 탭

- `D1-MedList`: 가족의 약 목록이에요. 단위 배지와 처방 요약을 보여 주고, 처방 없는 약도 보여요.
- `App-3-AddMedication`: 약 이름(RX-16), 단위 칩 9개(RX-15), 메모(0/200)를 적어요.
  - 주 버튼: `등록하고 반려동물에게 걸기`
  - 보조 버튼: `등록만 하기`
- `D2-MedDetail`: 약 상세예요.
  - 처방한 적이 있으면 이름과 단위를 잠가요(RX-22).
  - 먹이는 반려동물, 끝난 처방과 다시 먹이기, 다른 반려동물에게 걸기가 있어요.
- `D5-Prescribe`: 반려동물에게 약을 걸어요.
  - 이미 이 약을 먹는 반려동물은 회색이에요(RX-17).
  - 반복 4종, 시각마다 양(−/+), 시작일, 끝나는 날을 정해요(RX-3, 11, 12).
  - 밤 11시 이후 시각에는 경고를 보여 줘요.
- `D5-PrescribeToday`: 오늘 이미 처리한 약이면 시작일을 내일로 둬요(RX-12).
- `D6-RxEdit`: 처방을 고쳐요.
  - 바꾼 내용이 내일부터 적용된다고 안내해요(RX-14).
  - 그만 먹이기(처방 끝내기)가 있어요.
  - 기록이 있으면 삭제할 수 없다고 안내해요(RX-20).

### 가족 탭과 설정

- `App-5-Family`: 가족장이 보는 가족 탭이에요.
  - 초대 코드: 남은 시간, 복사, 카카오톡, 새 코드
  - 구성원: 가족장 왕관, 내보내기 메뉴
  - 반려동물 목록
  - 더 보기: 별이 된 아이들, 내보낸 사람, 가족 이름 바꾸기, 가족 삭제
- `App-5-FamilyNew`: 코드를 만들기 전이고, 반려동물이 없는 상태예요.
- `App-5-FamilyMember`: 가족장이 아닌 사람이 보는 화면이에요. 관리 메뉴를 숨겨요.
- `G9-MemberMenu`: 구성원 메뉴예요. 내보내기가 있어요(FAM-14).
- `G8-Blocked`: 내보낸 사람 목록과 차단 풀기예요(FAM-15).
- `G3-PetProfile`: 반려동물 정보를 고쳐요. 별로 보내기와 삭제는 가족장만 해요(PET-5, 6, 9).
- `G7-StarPets`: 별이 된 아이들이에요. 지난 기록 보기와 되돌리기가 있어요(PET-7, 10).
- `G1-Settings`: 설정이에요.
  - 내 프로필
  - 알림: 휴대폰 설정을 열어요.
  - 약관, 개인정보, 앱 버전
  - 로그아웃, 탈퇴
- `G4-MyProfile`: 아이콘과 닉네임을 바꿔요(MEM-10, 11).
- `G5-NextLeader`: 가족장이 탈퇴하기 전에 다음 가족장을 골라요(FAM-22).
- `G6-Withdraw`: 탈퇴를 확인해요(MEM-14, 15).

### 얼럿 카탈로그 (Z)

- `Z1`: 복용 다이얼로그
- `Z2`: 약·처방·반려동물 다이얼로그
- `Z3`: 가족·계정 다이얼로그
- `Z4`: 토스트
- `Z5`, `Z5b`: 입력 오류
- `Z6`: 오프라인
- `Z6b`: 서버 오류
- `Z6c`: 알림 권한 묻기
- `Z6d`: 시스템 다이얼로그
- `Z7`: 빈 상태
- `Z8`: 푸시 문구

## 6. 화면 이동

- **시작**: Splash → (토큰 없음) Login → Terms → SignupProfile → FamilyStart
  - 새 가족: FamilyName → PetRegister → 오늘
  - 참여: JoinCode → JoinConfirm → 오늘
- **로그인한 상태**: 가족이 없으면(FAM-19) FamilyStart로 가고, 있으면 마지막으로 본 가족의 오늘 화면으로 가요.
- **하단 탭 4개**: 오늘, 약, 기록, 가족. 가족 탭 오른쪽 위의 톱니바퀴를 누르면 설정이 열려요.
- **오늘 화면에서**: 줄을 누르면 R0 시트, 종을 누르면 C2, 가족 이름을 누르면 B7이 열려요.
- **푸시를 누르면**: 먼저 그 알림의 가족으로 바꾸고 화면을 열어요. 어떤 화면을 여는지는 `10-exceptions-and-copy.md` 6절의 표에 있어요.
- **알림 권한**: 첫 처방을 건 직후에 Z6c 시트로 이유를 보여 주고, 그다음 시스템 창을 띄워요.

## 7. 시간 규칙 (`YakCore/TimeRules.swift`, `core/domain/TimeRules.kt` 한곳에)

| 규칙 | 값 | 정책 |
|---|---|---|
| 기록할 수 있는 때 | 예정 1시간 전 ~ 그날 밤 12시 | DOSE-12, 14 |
| 놓침 | 예정 + 1시간을 넘긴 분부터 (8:00 → 9:01) | DOSE-5 |
| 실제 먹인 시각 범위 | 예정 1시간 전 ~ 지금 | DOSE-13 |
| 건너뛰기 | 그날 0시 ~ 밤 12시 | DOSE-15 |
| 취소 | 기록한 사람만, 그날 밤 12시까지 | DOSE-7 |
| 취소 뒤 상태 | 예정 + 1시간 전이면 아직 먹이지 않음, 지나면 놓침 | DOSE-8 |
| 잔소리 | 예정 시각 ~ 그날 밤 12시. 받는 사람마다 가족별 10분 | NOTI-4, 16 |
| 처방 시각·반복 변경 | 다음 날부터. 양은 지나지 않은 오늘 복용부터 바로 | RX-14 |

- 시각을 판정하는 쪽은 서버예요. 앱은 같은 규칙을 화면에 보여 줄 때만 써요.
- **두 앱이 똑같이 판정하도록** 경계값 사례를 `shared/time-rules-cases.json` 한 파일에 두고, iOS와 Android 테스트가 둘 다 이 파일을 읽어서 돌려요. 사례를 고치면 두 앱 테스트가 함께 바뀌어요. 첫 사례 묶음은 dev-kit에 있어요.
- 시간대는 기기 시간대가 아니라 가족의 시간대(Asia/Seoul)로 계산해요.
- 앱이 앞으로 오거나 다음 경계 시각(정각, 놓침이 되는 분, 자정)이 되면 오늘 화면을 다시 불러와요. iOS는 `scenePhase`, Android는 `Lifecycle.Event.ON_START`로 알아요.

## 8. 모션과 햅틱

자세한 명세는 **12-motion-and-interactions.md**(4절에 SwiftUI·Compose 구현 힌트), 움직이는 시안은 캔버스 M 줄과 `design/motion/M*.mp4`예요. 공통 값은 `Motion.swift` / `Motion.kt` 한곳에 있어요.

- 동작 줄이기: iOS `accessibilityReduceMotion`, Android 시스템 애니메이션 끄기(`rememberReduceMotion()`). 켜지면 이동·크기·흔들림을 0.15초 페이드로 바꿔요. 햅틱은 그대로예요.
- 햅틱 5종(success, warning, error, light, selection)만 써요. `Haptic.swift` / `Haptics.kt`.
- **먹였어요**(M1): 누름 0.96배 0.08초 → 배지 바뀜 0.12초, 햅틱 success → 숫자·진행바 0.5초 → 토스트 5초 되돌리기(M2).
- **완료 효과**(확정): 평소에는 발도장(M3b), 그날 마지막 약을 기록하면 마스코트(M3c)가 튀어나온 뒤 다 챙김(M7)으로 이어져요. 동작 줄이기가 켜지면 둘 다 빼고 배지만 바꿔요.
- **다 챙김**(M7): 머리 영역이 sleep 마스코트로 0.4초 크로스페이드.
- **충돌 409**(M4): 다이얼로그 좌우 흔들림 0.3초, 햅틱 warning.
- **시트**(M5): 0.35초 스프링으로 열림, 30% 넘게 끌거나 튕기면 닫힘.
- **잔소리**(M6): 종이비행기 0.4초, 햅틱 light.
- **놓침 전환**(M8), **당겨서 새로고침**(M10), **뼈대 로딩 0.3초 뒤**(M11), **코드 틀림 흔들림 + 햅틱 error**(M12), **스플래시 최대 1.2초**(M13).
- 줄 왼쪽 밀기(M9)는 선택 기능이라 처음엔 꺼 둬도 돼요.

## 9. 도메인과 API

- **두 앱이 함께 따르는 계약은 백엔드의 OpenAPI 문서예요.** 백엔드에서 `openapi.yaml`을 내보내 `shared/openapi.yaml`에 복사해 두고, 두 앱의 모델과 API 함수를 이 파일에 맞춰요. 백엔드가 준비되기 전에는 목 API가 이 계약을 흉내 내요.
- 데이터 모델과 API는 백엔드와 위키를 따라요. `02-domain.md`, `03-api.md`는 옛 초안이라 참고만 해요.
- 모델은 `YakCore/Model`, `core/domain/model`에 모아요. 두 앱의 모델 이름과 필드 이름을 똑같이 맞춰요.
- 사람은 Member라고 불러요. User 클래스는 만들지 않아요.
- 복용 상태는 네 가지예요.
  - `PENDING`: 아직 먹이지 않음
  - `GIVEN`: 먹임
  - `SKIPPED`: 건너뜀
  - `MISSED`: 놓침
  - 취소는 상태가 아니에요. 이력에 남는 기록이에요.
- 오류 응답에 따라 보여 줄 화면이에요.

  | 응답 | 보여 줄 것 |
  |---|---|
  | 409 이미 기록됨 | App-6 다이얼로그. 먼저 누른 사람의 이름과 시각을 보여 주고, 기록인지 건너뜀인지 구분해요. |
  | 409 그사이 바뀜 | Z6d의 `화면을 새로 불러왔어요` |
  | 429 잔소리 대기 | 받는 사람마다 남은 시간 |
  | 403 가족장 아님 | 토스트 `가족장만 할 수 있어요` |
  | 404 없음 | 토스트 `이미 삭제된 {대상}이에요` |
  | 401 로그인 만료 | Z6d의 다시 로그인 다이얼로그 |

- 서버 상태가 진실의 원천이에요. 앱은 누르면 바로 화면에 반영하고, 실패하면 원래대로 되돌린 뒤 서버 값으로 맞춰요.
- 오프라인일 때 누른 기록은 쌓아 두지 않아요. 동시 기록 규칙(DOSE-3) 때문이에요.
- 조사(이/가, 을/를, 은/는)는 `Josa.swift`, `Josa.kt` 한곳에서 처리해요. 닉네임과 반려동물 이름이 다 들어가기 때문이에요.
- 문구는 10-exceptions-and-copy.md를 그대로 써요. 두 앱 모두 한국어만 둬요(iOS `Localizable.xcstrings`, Android `strings.xml`의 키 이름을 같게).

## 10. 개발 순서

단계마다 **iOS를 먼저 만들고, 같은 단계를 Android로 옮겨요.** iPhone으로 먼저 써 보고, 맞으면 Android로 옮겨요. 두 앱이 한 단계 넘게 벌어지지 않게 해요.

1. **세팅**: 두 프로젝트, 토큰·글꼴·그림 넣기, 하단 탭 4개 뼈대, 공용 부품과 **부품 갤러리 화면**(화이트·다크·큰 글자)
2. **도메인과 목 API**: 모델, TimeRules와 공유 사례 테스트, Josa, MockApiClient
3. **시작하기**: Splash, Login, Terms, SignupProfile, FamilyStart, FamilyName, PetRegister, JoinCode, JoinConfirm
4. **오늘**: Home, DoseRow 상태 7개, R0~R3, 되돌리기 토스트, 동시 기록, 놓침, 내일 새벽
5. **약 탭**: MedList, AddMedication, MedDetail, Prescribe, RxEdit
6. **잔소리**: NudgeSheet, 대기 시간, 결과 토스트
7. **기록**: 달력, 반려동물 거르기, 그날 목록, 복용 상세
8. **가족 탭과 설정**: 초대 코드, 구성원, 내보내기, 차단 풀기, 반려동물, 별이 된 아이들, 가족 바꾸기, 내 프로필, 로그아웃, 탈퇴, 다음 가족장
9. **얼럿과 예외, 모션 다듬기**: Z 보드 전체, 오프라인, 서버 오류, 강제 업데이트, M1~M13
10. **실제 연결과 배포**: 카카오, Apple, FCM, 실제 백엔드, 알림 연결, TestFlight와 Play 내부 테스트

## 11. MVP 다음: 위젯과 워치 (지금 해 둘 준비)

지금 만들지는 않지만, 나중에 붙일 때 다시 짜지 않도록 처음부터 지켜요.

| 나중 기능 | iOS | Android | 지금 지킬 것 |
|---|---|---|---|
| 홈 화면 위젯 (다음 약, 오늘 3/6) | WidgetKit 확장 | Jetpack Glance 위젯 | 모델·TimeRules·API를 `YakCore` / `:core:domain`·`:core:data`에 둬요(UI 없이) |
| 위젯에서 바로 먹였어요 | App Intents (iOS 17 버튼 위젯) | Glance `actionRunCallback` | 기록 API를 화면 밖에서도 부를 수 있게 뷰모델이 아닌 저장소(Repository)에 둬요 |
| 잠금 화면 실시간 표시 | Live Activity (ActivityKit) | 진행 상태 알림 (Android 16 Live Updates) | 푸시 payload에 가족 ID·복용 ID를 꼭 넣어요 |
| 워치 | watchOS 앱 (SwiftUI) | Wear OS 앱 (Compose for Wear OS, 갤럭시 워치) | 색 토큰은 워치에서 다크만 써요(`AppColor`가 watchOS에서 다크 값을 써요) |
| 데이터 나눔 | App Group + Keychain 접근 그룹 | 같은 앱 프로세스, Wear OS는 Data Layer 또는 직접 API | **처음부터** 토큰을 Keychain 접근 그룹에, 설정을 App Group `UserDefaults`에 둬요. 나중에 옮기면 모두 다시 로그인해야 해요 |
