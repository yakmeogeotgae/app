# Plan: iOS 프로젝트, 토큰, 글꼴, 탭 뼈대

- 상태: 승인
- spec: `docs/spec/11-ios-project-setup.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `project.yml`, `YakKit/Package.swift`, `.swiftformat`, `Config/*.xcconfig`, entitlements. 테스트 스킴에 `YakCoreTests`, `YakmeogeotgaeTests`, `YakmeogeotgaeUITests` | `scripts/check.sh ios` 통과, AC-10(import 검색) |
| 2 | 토큰 6개 복사와 Swift 6 빌드 오류 수정, `Assets.xcassets`, AppIcon, 글꼴 4종과 `UIAppFonts` | AC-1(앱 단위 테스트: 표시 이름), AC-7(앱 단위 테스트: `UIFont(name:)` 4종), AC-1 아이콘은 [화면] 홈 화면 |
| 3 | YakCore `SharedContainer`: Info.plist에서 App Group과 Keychain 접근 그룹 읽기 (TDD) | AC-8(둘 다 있음, 하나 없음, 빈 값) |
| 4 | Release 빌드 단계의 Team ID 검사 스크립트 | AC-9(빈 값, `PLACEHOLDER_`, 실제 값, Debug를 스크립트로 직접 실행) |
| 5 | `AppTab`과 문구 키, `AppTabBar`, `RootView`, 탭 화면 4개 | AC-2, AC-3, AC-4, AC-5(UI 테스트), `AppTab` 순서·아이콘·이름(앱 단위 테스트) |
| 6 | 스크린샷 App-2-Home 화이트·다크·큰 글자를 찍고 시안의 탭 바와 맞춤 | AC-6 |

## 구조
```
ios/
  project.yml                      XcodeGen. 앱, 앱 단위 테스트, UI 테스트, 패키지 YakKit
  .swiftformat
  Config/Base.xcconfig             #include? "Secrets.xcconfig" (Git 밖, DEVELOPMENT_TEAM)
  App/
    YakmeogeotgaeApp.swift         @main → RootView
    RootView.swift                 @State selectedTab: AppTab, 켜진 탭의 화면 + .safeAreaInset(.bottom) { AppTabBar }
    AppTab.swift                   enum AppTab: today, medication, history, family (아이콘, 문구 키)
    Features/Today/TodayScreen.swift
    Features/Medication/MedicationListScreen.swift
    Features/History/HistoryScreen.swift
    Features/Family/FamilyScreen.swift
    Resources/Assets.xcassets      dev-kit 복사 + AppIcon
    Resources/Fonts/*.otf
    Resources/Localizable.xcstrings
    Resources/Info.plist           UIAppFonts, YakAppGroupID, YakKeychainAccessGroup
    Yakmeogeotgae.entitlements     application-groups, keychain-access-groups
  Scripts/check-release-team.sh    Release 빌드 단계
  Tests/YakmeogeotgaeTests/        글꼴, 표시 이름, AppTab
  Tests/YakmeogeotgaeUITests/      탭 바 동작과 접근성
  YakKit/
    Package.swift                  iOS 17, Swift 6, 경고를 오류로
    Sources/YakDesign/Tokens/      dev-kit/ios/DesignSystem
    Sources/YakDesign/Components/AppTabBar.swift   AppTabBarItem(id, title, icon) 배열 + 선택 Binding
    Sources/YakCore/SharedContainer.swift          Foundation만
    Tests/YakCoreTests/
```

- 의존: App → YakDesign, YakCore. YakDesign과 YakCore는 서로 가져오지 않는다.
- 뷰모델은 아직 없다. 탭 선택은 `RootView`의 `@State` 하나다.
