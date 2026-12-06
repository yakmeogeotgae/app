# Plan: Android 공용 부품과 갤러리

- 상태: 승인
- spec: `docs/spec/14-android-components.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `:core:designsystem`에 `res/values/strings.xml`(부품 문구 키), `ComponentMetrics.kt`, 테스트 의존(Compose UI 테스트, 코루틴 테스트) | AC-25(Robolectric 단위 테스트: 키마다 iOS와 같은 문구, 의존 검색) |
| 2 | `AppButton`, `ButtonKind`, `ButtonSize`, `ButtonWidth` | AC-3([화면] Gallery-Buttons), AC-24(누름은 #13의 `pressScale`) |
| 3 | `StatusBadge`, `InfoBanner`, `ChoiceChip`, `Segmented` | AC-10([화면] Gallery-Status), AC-11(Compose 테스트: 칩·세그먼트 선택됨) |
| 4 | `PetAvatar`, `MemberAvatar`, `Mascot`, `EmptyState`, `FullScreenError`, `PawBurst` | AC-22([화면] Gallery-Images ↔ Z7, Z6b), AC-23(단위 테스트: 동작 줄이기면 발도장 0개, 시차 0.1초) |
| 5 | `DoseRowItem`, `DoseRowState`, `DoseRow`, `TimeHeader`, `DoneFold`, `TodayHeader` (TDD: 상태별 오른쪽 영역과 접근성 문장) | AC-5·AC-6(단위 테스트: 상태 7개 / Compose 테스트: 누름 콜백), AC-8(단위 테스트: 접근성 문장, Compose 테스트: 버튼 이름과 44dp), AC-9(Compose 테스트), AC-4·AC-7([화면] Gallery-Today ↔ App-2-Home, Gallery-DoseRow 큰 글자) |
| 6 | `AppTextField`, `DoseStepper`, `CodeInput`, `AppCheck`, `AppRadio`, `TimeWheel` (TDD: 글자 수, 코드 거르기) | AC-13(단위 테스트: 29·30·31자), AC-14(단위 테스트: 소문자, 기호, 7자째, 6자 완료 한 번), AC-15(단위 테스트: 동작 줄이기면 흔들지 않음, [화면]), AC-12([화면] Gallery-Inputs ↔ Z5, Z5b) |
| 7 | `AppSheet`, `AppDialog`·`AppDialogActions`, `ToastState`·`AppToast`·`ToastHost`, `AppEntrance` (TDD: 토스트 시간과 바꾸기, 끌어 닫기 판정) | AC-16(단위 테스트: 30%·속도 700, Compose 테스트: 열기), AC-17(Compose 테스트: 바깥 누름에 남음), AC-18([화면] Gallery-Dialogs ↔ Z1), AC-19(단위 테스트: 3초·5초, 바꾸기 / Compose 테스트: 행동 누름), AC-20([화면] Gallery-Toasts ↔ Z4), AC-24(단위 테스트: 동작 줄이기면 페이드) |
| 8 | `AppTopBar`, `PageTitle`, `SectionTitle`, `ListRow`, `AppCard`, `BottomCTA` | AC-21([화면] Gallery-Frames) |
| 9 | `ComponentGallery`와 쪽 9개(`src/debug`), `GalleryHost`·`GalleryEntry`(app `src/debug`, `src/release`), `MainActivity`의 인텐트 추가 값 | AC-1(Robolectric 테스트: 길게 누르면 열리고 닫기로 가족 탭), AC-2(검색: `src/main`에 갤러리 참조 없음, `:app:compileReleaseKotlin` 통과) |
| 10 | 스크린샷: 갤러리 쪽 9개 × 화이트·다크·큰 글자를 찍고 시안과 iOS 스크린샷에 맞춤, `docs/shots/android/`에 둠 | AC-3, AC-4, AC-5, AC-7, AC-10, AC-12, AC-18, AC-20, AC-21, AC-22 |
| 11 | 모든 부품의 `@Preview` 화이트·다크 확인 | AC-25(검색: 부품 파일마다 `@Preview(name = "화이트")`, `@Preview(name = "다크")`) |

## 구조
```
android/core/designsystem/
  build.gradle.kts                    testImplementation: compose-ui-test-junit4, coroutines-test / debugImplementation: ui-test-manifest
  src/main/res/values/strings.xml     부품 안의 고정 문구 (iOS Localizable.xcstrings와 같은 키)
  src/main/java/.../designsystem/
    ComponentMetrics.kt               ComponentSize, ComponentInset, ComponentMotion
    component/
      AppButton.kt                    ButtonKind, ButtonSize, ButtonWidth
      StatusBadge.kt InfoBanner.kt ChoiceChip.kt Segmented.kt
      Avatars.kt                      PetAvatar, MemberAvatar, Mascot
      EmptyState.kt                   EmptyState, FullScreenError
      PawBurst.kt
      DoseRow.kt                      DoseRowItem, DoseRowState, DoseRowLayout(상태 → 오른쪽 영역, 접근성 문장)
      TodayHeader.kt TimeHeader.kt DoneFold.kt
      AppTextField.kt                 FieldCounter
      CodeInput.kt                    CodeFilter
      DoseStepper.kt AppCheck.kt(AppCheck, AppRadio) TimeWheel.kt
      AppEntrance.kt                  등장 방식(동작 줄이기면 페이드)
      AppSheet.kt                     SheetDrag
      AppDialog.kt                    AppDialogContent, AppDialogIcon, AppDialogButton, AppDialogActions
      AppToast.kt                     AppToastItem, AppToastAction, ToastState, ToastHost
      AppTopBar.kt PageTitle.kt(PageTitle, SectionTitle) ListRow.kt AppCard.kt(AppCard, BottomCTA)
  src/debug/java/.../designsystem/gallery/
    ComponentGallery.kt               GalleryPage(쪽 이름), GalleryLaunch(쪽, 끝에서 열기, 띄운 채 열기)
    Gallery*Page.kt                   쪽 9개
  src/test/java/.../designsystem/     DesignText, DoseRowLayout, FieldCounter, CodeFilter, ToastState, SheetDrag, PawBurst, AppEntrance, 부품 동작(Compose)
android/app/
  src/debug/java/.../gallery/GalleryDebug.kt    GalleryHost(인텐트 값 → 갤러리), GalleryEntry(오른쪽 위 44dp 길게 누르기)
  src/release/java/.../gallery/GalleryDebug.kt  같은 이름의 빈 구현
  MainActivity.kt                     GalleryHost { RootScreen() }
  feature/family/FamilyScreen.kt      GalleryEntry를 오른쪽 위에 둠
  src/test/.../GalleryEntryTest.kt    AC-1
```

- 의존: 부품은 값(문자열, 상태 타입, 그림 enum)과 콜백만 받는다. `:core:domain`을 가져오지 않는다.
- 상태: 부품은 화면 상태를 들지 않는다. 값과 콜백으로 받는다. `DoneFold`의 펼침과 입력 포커스처럼 부품 안의 모양 상태만 `remember`로 둔다. 토스트는 `ToastState` 하나가 든다.
