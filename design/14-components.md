# 약먹었개 컴포넌트 명세 (v1.1 · 2026-12-06, 디자인 v1.1 기준)

- iOS(SwiftUI)와 Android(Compose)가 함께 쓰는 명세예요. 값은 DESIGN.md v1.1 토큰 이름으로 적었어요.
- 토큰 코드는 `dev-kit/ios/DesignSystem/`, `dev-kit/android/designsystem/`에 있어요. 두 플랫폼의 이름표는 12절이에요.
- 각 컴포넌트는 화이트와 다크를 같은 토큰 이름으로 써요. 색 값을 직접 쓰지 않아요.
- 그림 원본 SVG는 `dev-kit/assets/`에 있어요(아이콘 36, 마스코트 10, 반려동물 8, 회원 8, 발도장). 미리보기는 `dev-kit/assets/_preview.png`예요.
- 바로 넣을 수 있는 변환본: iOS `dev-kit/ios/Assets.xcassets`, Android `dev-kit/android/res/drawable/*.xml`. 이름은 두 플랫폼이 같아요(`ic_bell`, `mascot_happy_sticker`, `pet_dog1`, `member_sun`, `effect_paw`).
- 크기 단위는 pt/dp(시안의 px와 같음)예요.

## 0. 기초

| 이름 | 값 |
|---|---|
| 간격 | 4, 6, 8, 10, 12, 14, 16, 20, 24, 28 (화면 좌우 여백 20) |
| 모서리 | 칩 999, 입력·배너·작은 버튼 14, 주요 버튼 16, 카드 20, 다이얼로그 24, 시트 28 |
| 그림자 | 시트·다이얼로그·토스트만 `shadow` 한 단계 |
| 누를 곳 | 최소 44×44 |
| 글꼴 | Pretendard 500·600·700·800, 숫자는 고정폭 |
| 글자 크기 | DESIGN.md 글자 표 (목록 17/700, 보조 13~14, 버튼 16/700 등) |

## 1. 버튼 `AppButton`

| 속성 | 값 |
|---|---|
| kind | primary(accent/onAccent), secondary(soft/text), tint(tint/accent), dark(text/page), danger(missBg/miss), dangerSolid(miss/흰색), outline(투명, line 1.5 테두리), ghost(투명/sub), kakao, apple |
| size | large: 높이 54, 모서리 16, 글자 16/700 · small: 높이 40, 모서리 14, 글자 14/700 |
| width | 꽉 참(기본) 또는 글자에 맞춤(좌우 16) |
| icon | 앞쪽 아이콘 18, 간격 7 |
| disabled | disabled/disabledText. 단, 규칙 4: 못 하는 행동은 가능하면 끄지 말고 "언제부터"를 글로 보여 줘요 |
| 누름 | 0.96배 80ms (12-motion 0절) |
| 쓰는 곳 | 모든 화면 아래 행동, 다이얼로그 버튼(최대 2개, 같은 너비, 왼쪽이 그만두기) |

## 2. 복용 줄 `DoseRow` — 가장 중요한 부품

| 부분 | 값 |
|---|---|
| 배치 | [반려동물 아바타 44] 12 [약 이름 17/700 · 보조 14 sub] [오른쪽 영역] , 위아래 13 |
| 보조 줄 | `콩이 · 오후 8:00`. 놓침이면 앞에 `놓침 · `(miss, 700) |
| 오른쪽: wait | `오후 9:00부터 / 기록할 수 있어요` 13/600 hint, 오른쪽 정렬 2줄 |
| 오른쪽: ready | 먹였어요 버튼(accent, 모서리 12, 위아래 11 좌우 16, 15/700) |
| 오른쪽: due | 잔소리 버튼(44×44 soft, 종 아이콘 19 sub) + 먹였어요 버튼 |
| 오른쪽: miss | 잔소리 버튼 + 먹였어요 tint 버튼 |
| 오른쪽: done | 배지 `먹임`(done) + 아래 줄에 회원 아이콘 16 · 이름 · 시각 |
| 오른쪽: skip | 배지 `건너뜀`(skip, 겹화살표) + 사유 |
| 오른쪽: closed | 배지 `놓침`(miss), 버튼 없음(자정 지남) |
| 줄 누름 | R0 복용 메뉴 시트 열기 |
| 글자 커짐 | 큰 글자에서는 오른쪽 버튼이 줄 아래로 내려가 꽉 찬 너비가 돼요 |
| 모션 | M1(먹였어요), M2(되돌리기), M3b·M3c(완료 효과), M8(놓침 전환), M9(밀기, 선택) |

## 3. 오늘 머리 영역 `TodayHeader`

| 모드 | 모양 |
|---|---|
| 화이트 | 위쪽 accent 면(높이 약 262) + 흰 목록 시트가 모서리 26으로 겹쳐 올라옴 |
| 다크 | page 배경 + 좌우 16 여백의 accent 카드(모서리 26, 높이 154) |
| 내용 | 가족 이름 19/800 + 아래 화살표 · 날짜 14/700 · `오늘 3/6 / 챙겼어요` 28/800 · 진행바(높이 8, 흰색 30% 바탕) · 오른쪽 마스코트(sticker, 128) |
| 표정 | 기본 happy, 먹였어요 직후 cheer, 놓침 있으면 sad, 다 챙김 sleep |

## 4. 시각 머리글 `TimeHeader`, 접힌 줄 `DoneFold`

- TimeHeader: 왼쪽 `오후 8:00 · 지금` 14/700 sub, 오른쪽 안내 12.5/600 hint(놓침이면 miss). 위 여백 10.
- DoneFold: soft 면, 모서리 16, 안쪽 12×14. 왼쪽 doneBg 원 26에 체크, `3개 모두 챙겼어요` 14/700, 시각 12 sub, 오른쪽 `펼치기` + 아래 화살표.

## 5. 상태 표시

| 컴포넌트 | 값 |
|---|---|
| 배지 `StatusBadge` | 모서리 999, 위아래 4 좌우 9, 12/700. kind: done, miss, skip, neutral, accent, info, warn. 아이콘 12 앞에 |
| 배너 `InfoBanner` | 모서리 14, 안쪽 12×14, 아이콘 18 + 본문 13.5/600 (text 색), 오른쪽 행동 글자(선택). kind: info, warn, miss, accent, neutral |
| 칩 `ChoiceChip` | 모서리 999, 위아래 9 좌우 13, 13.5. 꺼짐 soft/text, 켜짐 tint/accent + accent 1.5 테두리 |
| 세그먼트 `Segmented` | soft 바탕 모서리 14 안쪽 4, 고른 칸 surface + 옅은 그림자, 13.5 |

## 6. 입력

| 컴포넌트 | 값 |
|---|---|
| 입력 칸 `AppTextField` | field 바탕, 모서리 14, 높이 54(여러 줄 최소 96), 좌우 14, 16/600. 위 라벨 13/700 sub, 아래 힌트 또는 오류(13, 경고 아이콘 14 miss) + 글자 수 12 hint |
| 상태 | 기본(테두리 없음), 포커스(accent 1.5), 오류(miss 1.5), 잠김(자물쇠 아이콘, sub 글자) |
| 수량 `DoseStepper` | field 바탕 줄 안에 시각 16/700 + 흰 칸 [− 수량 +] 30×30 버튼, 오른쪽 지우기 x |
| 코드 입력 `CodeInput` | 6칸, 칸 높이 58 모서리 14, 글자 24/800, 포커스 accent, 오류 miss + 흔들림(M12) |
| 체크·라디오 | 22, 켜짐 accent, 꺼짐 line 2 테두리 |
| 시각 고르기 | 오전/오후 · 시 · 분 휠, 가운데 줄 강조. R1 화면 참고 |

## 7. 겹치는 화면

| 컴포넌트 | 값 |
|---|---|
| 시트 `AppSheet` | sheet 바탕, 위 모서리 28, 안쪽 14·20·34, 손잡이 40×5 line. 열기 0.35s 스프링, 30% 끌면 닫힘(M5) |
| 다이얼로그 `AppDialog` | 좌우 28 여백, 모서리 24, 안쪽 24·20·18. 아이콘(선택) · 제목 19/800 · 본문 14.5 sub · 버튼 최대 2개. 바깥 눌러 닫히지 않음 |
| 토스트 `AppToast` | 좌우 16, 탭 바 위 104, toast 바탕, 모서리 16, 안쪽 14×16, 아이콘 18 + 14/700, 오른쪽 행동(accent). 되돌리기 있으면 5초 + 줄어드는 막대 |
| 뒤 어둡게 | overlay |

## 8. 틀

| 컴포넌트 | 값 |
|---|---|
| 앱 바 `AppTopBar` | 높이 48, 왼쪽 뒤로/닫기 아이콘 24, 가운데 제목 16.5/700(+부제 11.5), 오른쪽 accent 글자 행동 |
| 큰 제목 `PageTitle` | 26/800 자간 -4%, 아래 설명 15 sub |
| 섹션 제목 | 17/800 + 오른쪽 13/700 sub |
| 목록 줄 `ListRow` | [왼쪽 아이콘·아바타] 12 [제목 16/700, 보조 13.5 sub] [오른쪽] [›], 위아래 13, 아래 line |
| 카드 `AppCard` | surface, line 1 테두리, 모서리 20, 안쪽 16 |
| 하단 탭 `AppTabBar` | 오늘(clock) 약(pill) 기록(cal) 가족(users). 아이콘 23, 글자 11, 켜짐 accent 700, 꺼짐 hint. tab 바탕 + 위 line |
| 아래 고정 행동 `BottomCTA` | 좌우 20, 아래 34, 버튼 사이 10. 위쪽은 page로 자연스럽게 덮음 |

## 9. 그림

| 컴포넌트 | 값 |
|---|---|
| 반려동물 아바타 `PetAvatar` | 원, 크기 16~64(줄 44). 파일 `avatars/pets/dog1~4, cat1~4.svg`. 선택 시 accent 2.5 링 |
| 회원 아바타 `MemberAvatar` | 원, 크기 16~48. `avatars/members/sun…drop.svg`. 탈퇴 회원은 점선 원 |
| 마스코트 `Mascot` | mood: happy, cheer, sleep, sad, worry. 코랄 위에선 `-sticker` 파일. 쓰는 곳은 DESIGN.md 마스코트 절 |
| 빈 상태 `EmptyState` | 마스코트 64 + 제목 16/800 + 설명 13 sub + tint 작은 버튼(선택) |
| 전체 화면 오류 | 마스코트 sad 110 + 제목 22/800 + 설명 + 다시 시도 |
| 발도장 | `effects/paw.svg`, 완료 효과(M3b)에만 |

## 10. 화면별로 많이 쓰는 조합

- 오늘(App-2, C1, H2~H5): TodayHeader + DoneFold + TimeHeader + DoseRow + AppTabBar + AppToast
- 복용 메뉴(R0~R3): AppSheet + ListRow + 시각 고르기 + AppButton(dark)
- 약·처방(D1~D6, App-3): AppTopBar + AppTextField + ChoiceChip + Segmented + DoseStepper + BottomCTA
- 가족(App-5, G*): ListRow + MemberAvatar + PetAvatar + InfoBanner + AppDialog
- 얼럿(Z1~Z8): AppDialog, AppToast, InfoBanner, EmptyState 카탈로그

## 11. 만드는 순서

1. 토큰 코드와 그림 파일 넣기 (dev-kit 그대로 복사)
2. 컴포넌트 갤러리 화면 하나에 위 부품을 모두 띄우기 (화이트·다크, 큰 글자)
3. 시뮬레이터·에뮬레이터 스크린샷을 screens/ PNG, 캔버스 Z·M 줄과 나란히 놓고 맞춰 보기
4. 그다음 화면을 05-prompts 순서대로. 단계마다 iOS 먼저, 같은 단계를 Android로

## 12. 이름표 (SwiftUI ↔ Compose)

두 앱에서 이름을 똑같이 맞춰요. 그래야 Claude Code가 한쪽 코드를 보고 다른 쪽으로 옮기기 쉬워요.

### 토큰

| 명세 | SwiftUI | Compose |
|---|---|---|
| 색 `accent` | `AppColor.accent` | `YakTheme.colors.accent` |
| 글자 `목록 17/700` | `.appFont(AppFont.listTitle)` | `style = AppType.listTitle` |
| 간격 `20` | `Space.s20`, `Space.screen` | `Space.s20`, `Space.screen` |
| 모서리 `카드 20` | `Radius.card` | `Radius.card`, `AppShapes.card` |
| 크기 `누를 곳 44` | `Size.touch` | `Sizes.touch` |
| 그림자 | `.appShadow()` | `Modifier.appShadow(shape, colors)` |
| 누름 0.96배 | `.buttonStyle(PressScaleStyle())` | `Modifier.pressScale(interactionSource)` |
| 흔들림 | `.shake(trigger:)` | `Motion.shake` + `Animatable` |
| 모션 길이·곡선 | `Motion.swap`, `Motion.enter()`, `Motion.spring` | `Motion.SWAP`, `Motion.enter()`, `Motion.springSpec()` |
| 동작 줄이기 | `@Environment(\.accessibilityReduceMotion)` | `rememberReduceMotion()` |
| 햅틱 | `Haptic.success.play()` 또는 `.sensoryFeedback` | `rememberHaptic()(Haptic.Success)` |
| 아이콘 | `AppIcon.bell.image()` | `Icon(painterResource(AppIcons.bell), null, tint = ...)` |
| 마스코트 | `Mascot(.happy, size:, sticker:)` | `MascotMood.Happy.drawable(sticker)` |

### 컴포넌트

| 명세 | SwiftUI (`View`) | Compose (`@Composable`) | 플랫폼 메모 |
|---|---|---|---|
| AppButton | `AppButton(_:kind:size:icon:action:)` | `AppButton(text, onClick, kind, size, icon)` | `kind`는 두 쪽 모두 enum `ButtonKind` |
| DoseRow | `DoseRow(dose:onTap:onGive:onNudge:)` | `DoseRow(dose, onTap, onGive, onNudge)` | 상태는 enum `DoseRowState` 7개. 큰 글자: iOS `ViewThatFits`/`dynamicTypeSize`, Android `fontScale`로 버튼을 아래로 |
| TodayHeader | `TodayHeader` | `TodayHeader` | 화이트·다크 모양이 달라요. `colorScheme` / `YakTheme.colors.isDark`로 나눠요 |
| TimeHeader, DoneFold | `TimeHeader`, `DoneFold` | `TimeHeader`, `DoneFold` | DoneFold 펼침: iOS `DisclosureGroup` 대신 직접 만든 접힘, Android `AnimatedVisibility` |
| StatusBadge | `StatusBadge(_:kind:)` | `StatusBadge(text, kind)` | |
| InfoBanner | `InfoBanner` | `InfoBanner` | |
| ChoiceChip | `ChoiceChip` | `ChoiceChip` | Material `FilterChip`은 쓰지 않아요(모양이 달라요) |
| Segmented | `Segmented` | `Segmented` | 시스템 `Picker(.segmented)`·`SegmentedButton`은 모양이 달라 직접 만들어요 |
| AppTextField | `AppTextField` | `AppTextField` | Android는 `BasicTextField`로 감싸요(Material `TextField` 모양 X) |
| DoseStepper | `DoseStepper` | `DoseStepper` | |
| CodeInput | `CodeInput` | `CodeInput` | 숨긴 입력 하나 + 칸 6개 그림. iOS `.textContentType(.oneTimeCode)` 쓰지 않음(초대 코드라서) |
| 체크·라디오 | `AppCheck`, `AppRadio` | `AppCheck`, `AppRadio` | |
| 시각 고르기 | `DatePicker(.wheel)` + 스타일 | 직접 만든 휠(`LazyColumn` + snap) | Android 기본 `TimePicker`는 다이얼 모양이라 쓰지 않아요 |
| AppSheet | `.appSheet(isPresented:)` | `AppSheet(onDismiss)` | iOS `.sheet` + `.presentationDetents` + `.presentationCornerRadius(28)`, Android `ModalBottomSheet`(shape·dragHandle 바꿈) |
| AppDialog | `.appDialog(...)` 오버레이 | `AppDialog` (`Dialog` + 직접 그린 카드) | 시스템 `alert`는 쓰지 않아요. 바깥 눌러 닫히지 않음 |
| AppToast | `ToastCenter`(환경 객체) + `.toastHost()` | `ToastHost` + `ToastState` | 되돌리기 5초. 탭 바 위 104 |
| AppTopBar | `AppTopBar` (+ `.toolbar(.hidden)`) | `AppTopBar` | 시스템 내비게이션 바 모양 대신 직접 그려요. 뒤로 밀기 제스처는 살려요 |
| PageTitle | `PageTitle` | `PageTitle` | |
| ListRow | `ListRow` | `ListRow` | |
| AppCard | `AppCard` | `AppCard` | |
| AppTabBar | `TabView` + 직접 그린 탭 바 | `Scaffold(bottomBar = AppTabBar)` | iOS는 기본 탭 바(iOS 26 유리 모양)와 달라서 직접 그려요 |
| BottomCTA | `.safeAreaInset(edge: .bottom) { BottomCTA }` | `Scaffold(bottomBar)` 또는 `Box` 아래 고정 | |
| PetAvatar | `PetAvatar(icon:size:selected:)` | `PetAvatar(icon, size, selected)` | 원으로 자르기 `clipShape(Circle())` / `clip(CircleShape)` |
| MemberAvatar | `MemberAvatar(icon:size:)` | `MemberAvatar(icon, size)` | 탈퇴 회원: 점선 원 |
| Mascot | `Mascot(.sad, size: 110)` | `Mascot(MascotMood.Sad, 110.dp)` | |
| EmptyState, 전체 화면 오류 | `EmptyState`, `FullScreenError` | `EmptyState`, `FullScreenError` | |
| 발도장 효과 | `PawBurst` | `PawBurst` | M3b, 동작 줄이기면 생략 |

### 두 플랫폼이 다르게 해도 되는 것

- 화면 넘김 모양과 뒤로 가기(iOS 밀기, Android 뒤로 버튼·제스처)는 각 플랫폼 기본을 따라요.
- 시스템 공유 시트, 알림 권한 창, 사진·설정 열기는 각 플랫폼 것을 써요.
- 그 밖의 모양(색, 글자, 모서리, 버튼, 시트, 다이얼로그, 토스트)은 두 앱이 똑같아야 해요. Material·iOS 기본 모양이 나오면 고쳐요.
