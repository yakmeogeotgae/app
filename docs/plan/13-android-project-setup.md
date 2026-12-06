# Plan: Android 프로젝트, 토큰, 글꼴, 탭 뼈대

- 상태: 승인
- spec: `docs/spec/13-android-project-setup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | Gradle 래퍼, `settings.gradle.kts`, 버전 카탈로그, 모듈 4개의 `build.gradle.kts`, ktlint, Hilt(`@HiltAndroidApp`, `@AndroidEntryPoint`) | `scripts/check.sh android` 통과, AC-10(의존 선언과 import 검색) |
| 2 | 토큰 7개 복사와 빌드 오류 수정, drawable 63개, 글꼴 4종, 적응형 아이콘, `app_name` | AC-1(단위 테스트: 앱 이름, 아이콘 리소스), AC-7(단위 테스트: 글꼴 4종을 읽음), AC-1 아이콘은 [화면] 런처 |
| 3 | 매니페스트(백업 끔, 평문 통신 없음), Release R8 | AC-12(매니페스트와 빌드 설정 확인, Release 빌드 통과) |
| 4 | `AppTab`과 문구 키, `AppTabBar`, `RootScreen`, 탭 화면 4개, `MainActivity` edge-to-edge (TDD) | AC-2, AC-3, AC-4, AC-5(Compose UI 테스트), `AppTab` 순서·아이콘·이름(단위 테스트), AC-11(화면) |
| 5 | 스크린샷 App-2-Home 화이트·다크·큰 글자를 찍고 시안과 iOS 스크린샷의 탭 바에 맞춤 | AC-6, AC-11 |

AC-8, AC-9는 Android에 해당하지 않아 검증할 내용이 없다(spec).

## 구조
```
android/
  settings.gradle.kts              :app, :core:designsystem, :core:domain, :core:data
  build.gradle.kts                 플러그인 선언(apply false), ktlint를 모든 모듈에
  gradle/libs.versions.toml
  gradle/wrapper/
  app/
    build.gradle.kts               Hilt, Compose, Robolectric. Release: minify, shrinkResources
    src/main/AndroidManifest.xml   allowBackup=false, MainActivity만 exported, 세로 고정
    src/main/java/app/yakmeogeotgae/
      YakApplication.kt            @HiltAndroidApp
      MainActivity.kt              @AndroidEntryPoint, enableEdgeToEdge, YakTheme { RootScreen() }
      RootScreen.kt                rememberSaveable 선택 탭, Scaffold(bottomBar = AppTabBar), 켜진 탭 화면 하나
      AppTab.kt                    enum AppTab(titleRes, icon), @Composable AppTab.items()
      feature/today/TodayScreen.kt
      feature/medication/MedicationListScreen.kt
      feature/history/HistoryScreen.kt
      feature/family/FamilyScreen.kt
    src/main/res/values/strings.xml          app_name, tab_*
    src/main/res/mipmap-anydpi-v26/ic_launcher.xml
    src/main/res/mipmap-*/ic_launcher_foreground.png, ic_launcher_background.png
    src/test/                      AppTab, 앱 이름, 탭 바 동작과 접근성(Robolectric + Compose UI 테스트)
  core/designsystem/
    src/main/java/app/yakmeogeotgae/core/designsystem/   dev-kit 토큰 7개
    src/main/java/app/yakmeogeotgae/core/designsystem/component/AppTabBar.kt   AppTabBarItem(id, title, icon) 목록 + 선택 + onSelect
    src/main/res/drawable/         dev-kit 그림 63개
    src/main/res/font/             pretendard_medium.otf 외 3개
    src/test/                      글꼴 4종
  core/domain/                     kotlin("jvm"). 이번에는 빈 모듈
  core/data/                       Android 라이브러리, :core:domain에 의존. 이번에는 빈 모듈
```

- 의존: `:app` → `:core:designsystem`, `:core:data`, `:core:domain`. `:core:data` → `:core:domain`. `:core:designsystem`은 다른 core 모듈을 가져오지 않는다.
- 뷰모델은 아직 없다. 탭 선택은 `RootScreen`의 `rememberSaveable` 하나다.
