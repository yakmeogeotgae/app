# Plan: iOS 공용 부품과 갤러리

- 상태: 승인
- spec: `docs/spec/12-ios-components.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `YakKit/Package.swift`에 YakDesign 문구 카탈로그(`Resources/Localizable.xcstrings`)와 `YakDesignTests`, 스킴에 테스트 추가. `DesignText` 문구 키 | AC-25(키를 읽는 단위 테스트, import 검색) |
| 2 | `AppButton`, `ButtonKind`, `ButtonSize`, `ButtonWidth` | AC-3([화면] Gallery-Buttons), AC-24(누름은 #11의 `PressScaleStyle`) |
| 3 | `StatusBadge`, `InfoBanner`, `ChoiceChip`, `Segmented` | AC-10([화면] Gallery-Status), AC-11(UI 테스트: 칩·세그먼트 선택됨) |
| 4 | `PetAvatar`, `MemberAvatar`, `EmptyState`, `FullScreenError`, `PawBurst` | AC-22([화면] Gallery-Images ↔ Z7, Z6b), AC-23(동작 줄이기 분기 단위 테스트, [화면] 재생) |
| 5 | `DoseRowItem`, `DoseRowState`, `DoseRow`, `TimeHeader`, `DoneFold`, `TodayHeader` (TDD: 상태별 오른쪽 영역과 접근성 문장) | AC-5·AC-6(단위 테스트: 상태 7개마다 버튼·배지 / UI 테스트: 누름 콜백), AC-8(단위 테스트: 접근성 문장, UI 테스트: 버튼 이름), AC-9(UI 테스트), AC-4·AC-7([화면] Gallery-Today ↔ App-2-Home, Gallery-DoseRow 큰 글자) |
| 6 | `AppTextField`, `DoseStepper`, `CodeInput`, `AppCheck`, `AppRadio`, `TimeWheel` (TDD: 글자 수, 코드 거르기) | AC-13(단위 테스트: 29·30·31자 경계), AC-14(단위 테스트: 소문자, 기호, 7자째, 6자 완료 한 번), AC-15(동작 줄이기면 흔들지 않음은 #11 `shake` 사용, [화면]), AC-12([화면] Gallery-Inputs ↔ Z5, Z5b) |
| 7 | `.appSheet`, `.appDialog`·`AppDialogActions`, `ToastCenter`·`AppToast`·`.toastHost()` (TDD: 토스트 시간과 바꾸기) | AC-16(UI 테스트: 열기, [화면]), AC-17(UI 테스트: 바깥 누름에 남음), AC-18([화면] Gallery-Dialogs ↔ Z1), AC-19(단위 테스트: 3초·5초, 새 토스트가 앞 것을 바꿈 / UI 테스트: 행동 누름), AC-20([화면] Gallery-Toasts ↔ Z4), AC-24(동작 줄이기면 페이드) |
| 8 | `AppTopBar`, `PageTitle`, `SectionTitle`, `ListRow`, `AppCard`, `BottomCTA` | AC-21([화면] Gallery-Frames) |
| 9 | `ComponentGallery`와 쪽 9개(`#if DEBUG`), 가족 탭 오른쪽 위 길게 누르기, 실행 인자 `-gallery` | AC-1(UI 테스트: 길게 누르면 열리고 닫기로 닫힘), AC-2(검색: `Gallery/`의 모든 파일과 진입 코드가 `#if DEBUG` 안. Release 빌드는 Team ID 검사(#11 AC-9) 때문에 로컬에서 돌리지 않는다) |
| 10 | 스크린샷: 갤러리 쪽 9개 × 화이트·다크·큰 글자를 찍고 시안과 맞춤, `docs/shots/ios/`에 둠 | AC-3, AC-4, AC-5, AC-7, AC-10, AC-12, AC-18, AC-20, AC-21, AC-22 |
| 11 | 모든 부품의 `#Preview` 화이트·다크 확인 | AC-25(검색: 부품 파일마다 `#Preview("화이트")`, `#Preview("다크")`) |

## 구조
```
ios/YakKit/
  Package.swift                       YakDesign resources: [.process("Resources")], testTarget YakDesignTests
  Sources/YakDesign/
    Resources/Localizable.xcstrings   부품 안의 고정 문구 (spec "AI가 정한 것"의 키)
    Components/
      DesignText.swift                문구 키 → String (Bundle.module)
      AppButton.swift                 ButtonKind, ButtonSize, ButtonWidth
      StatusBadge.swift  InfoBanner.swift  ChoiceChip.swift  Segmented.swift
      Avatars.swift                   PetAvatar, MemberAvatar
      EmptyState.swift  FullScreenError.swift  PawBurst.swift
      DoseRow.swift                   DoseRowItem, DoseRowState, DoseRowLayout(상태 → 오른쪽 영역, 접근성 문장)
      TodayHeader.swift  TimeHeader.swift  DoneFold.swift
      AppTextField.swift              FieldCounter(글자 수, 넘음)
      CodeInput.swift                 CodeFilter(대문자, 영문·숫자, 6자)
      DoseStepper.swift  AppCheck.swift(AppCheck, AppRadio)  TimeWheel.swift
      AppSheet.swift                  .appSheet(isPresented:)
      AppDialog.swift                 AppDialogContent, AppDialogIcon, AppDialogActions, .appDialog(item:)
      AppToast.swift                  AppToastItem, ToastCenter, .toastHost()
      AppTopBar.swift  PageTitle.swift(PageTitle, SectionTitle)  ListRow.swift  AppCard.swift  BottomCTA.swift
    Gallery/ (#if DEBUG)
      ComponentGallery.swift          쪽 목록 + GalleryPage enum(실행 인자 이름)
      Gallery*Page.swift              쪽 9개
  Tests/YakDesignTests/               DoseRowLayout, FieldCounter, CodeFilter, ToastCenter, PawBurst, DesignText
ios/App/
  Features/Family/FamilyScreen.swift  #if DEBUG 오른쪽 위 44×44 길게 누르기 → fullScreenCover(ComponentGallery)
  RootView.swift                      #if DEBUG 실행 인자 -gallery 이면 갤러리를 바로 띄움
ios/Tests/YakmeogeotgaeUITests/
  GalleryUITests.swift                AC-1, AC-6, AC-9, AC-11, AC-16, AC-17, AC-19
```

- 의존: 부품은 값(문자열, 상태 enum, 토큰 그림 enum)과 콜백만 받는다. YakCore를 가져오지 않는다.
- 상태: 부품은 화면 상태를 들지 않는다. 바인딩으로 받는다. `DoneFold`의 펼침과 `TextField` 포커스처럼 부품 안의 모양 상태만 `@State`로 둔다. 토스트는 `ToastCenter` 하나가 든다.
