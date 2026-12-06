# Spec: Android 공용 부품과 갤러리

- 상태: 승인
- 티켓: #14
- 관련: iOS 짝 `docs/spec/12-ios-components.md`, `docs/05-prompts.md` 1-Android, `design/14-components.md` 0~9절·12절, `design/12-motion-and-interactions.md` 0절·1절(M5, M12)·"시트·다이얼로그·토스트", `design/10-exceptions-and-copy.md` 0절·5절·7절·8절, 화면 App-2-Home, Z1-DoseDialogs, Z4-Toasts, Z5-InputErrors, Z5b-InputErrors, Z6b-ServerError, Z7-Empty, `docs/spec/13-android-project-setup.md`

## 목표
14-components.md 1~9절의 부품을 `:core:designsystem`에 직접 그리고, 디버그 빌드의 부품 갤러리에서 모든 부품을 화이트·다크·큰 글자로 본다. iOS(#12)와 같은 이름, 같은 필드, 같은 동작이다. 다음 화면 티켓은 이 부품만 조합한다.

## 범위
- 할 것:
  - 14-components.md 12절 이름표의 부품 전부: `AppButton`, `DoseRow`, `TodayHeader`, `TimeHeader`, `DoneFold`, `StatusBadge`, `InfoBanner`, `ChoiceChip`, `Segmented`, `AppTextField`, `DoseStepper`, `CodeInput`, `AppCheck`, `AppRadio`, `TimeWheel`(시각 고르기), `AppSheet`, `AppDialog`, `ToastState`·`ToastHost`, `AppTopBar`, `PageTitle`, `SectionTitle`, `ListRow`, `AppCard`, `BottomCTA`, `PetAvatar`, `MemberAvatar`, `Mascot`, `EmptyState`, `FullScreenError`, `PawBurst`
  - 부품 갤러리 `ComponentGallery`와 디버그 빌드의 진입(가족 탭 오른쪽 위 길게 누르기, 실행 인자)
  - 모든 부품의 `@Preview` 화이트·다크
  - 부품 안의 고정 문구를 `:core:designsystem`의 `strings.xml`에 iOS와 같은 키로 둔다
- 안 할 것: iOS #12의 "안 할 것"과 같다.
  - M1, M2, M3c, M7, M8, M9: #21, #38의 Android 짝. 이번 `DoseRow`는 상태를 바로 바꿔 그린다.
  - 오프라인 먹였어요 버튼 모양: #37의 Android 짝
  - R1 시각 고르기 시트의 모양 맞춤(빠른 칩, 5분 단위, 고를 수 있는 범위): #22의 Android 짝
  - 화면이 부품을 조합하는 일, 앱 전체의 오버레이 호스트: 각 화면 티켓. 이번에는 갤러리가 자기 `ToastHost`를 단다.
- 먼저 필요: #12 (병합됨), #13 (병합됨)

## 수용 기준
번호는 iOS 짝(#12)과 같다. 결과가 iOS와 다른 곳만 "Android" 표시를 붙인다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | 디버그 빌드에서 가족 탭 화면의 오른쪽 위를 길게 누른다 | 부품 갤러리가 탭 바를 덮고 전체 화면으로 열린다. 갤러리의 닫기를 누르면 가족 탭으로 돌아간다 | 05-prompts 1-Android |
| AC-2 | [문서] 갤러리와 진입의 코드를 본다 (Android) | 갤러리 파일 전체와 가족 탭의 길게 누르는 칸, 실행 인자 처리가 `src/debug` 소스 세트에 있다. `src/release`에는 아무것도 그리지 않는 같은 이름의 진입만 있다. 릴리스 빌드에는 갤러리가 들어가지 않는다 | 05-prompts 1-Android "디버그 빌드에서" |
| AC-3 | [화면] 갤러리의 버튼 쪽을 화이트·다크·큰 글자로 본다 | `AppButton`의 kind 10개(primary, secondary, tint, dark, danger, dangerSolid, outline, ghost, kakao, apple)가 large(높이 54, 모서리 16, 16/700)와 small(높이 40, 모서리 14, 14/700), 꽉 참과 글자에 맞춤, 앞 아이콘 18, 꺼짐(disabled/disabledText)으로 보인다. 큰 글자에서 글자가 잘리지 않고 버튼이 높아진다 | 14-components 1절, DESIGN.md 버튼 종류, Z1 |
| AC-4 | [화면] 갤러리의 오늘 쪽을 화이트·다크로 본다 | `TodayHeader`, `DoneFold`, `TimeHeader`, `DoseRow`(miss, due, wait)가 App-2-Home(화이트, 다크)의 탭 바 위 부분과 같다. 화이트는 accent 면 위로 page 면이 모서리 26으로 겹쳐 올라오고, 다크는 좌우 16 여백의 accent 카드(모서리 26)다 | App-2-Home, dark/App-2-Home, 14-components 2~4절 |
| AC-5 | [화면] 갤러리의 복용 줄 쪽을 화이트·다크로 본다 | `DoseRow` 상태 7개가 보인다. wait: `오후 9:00부터` / `기록할 수 있어요` 13/600 hint 오른쪽 정렬 2줄. ready: 먹였어요(accent). due: 잔소리(44×44 soft, 종 19 sub) + 먹였어요(accent). miss: 잔소리 + 먹였어요(tint), 보조 줄 앞 `놓침 · `(miss, 700). done: 배지 `먹임`(체크) + 아래 줄 회원 아이콘 16 · 이름 · 시각. skip: 배지 `건너뜀`(겹화살표) + 사유. closed: 배지 `놓침`, 버튼 없음 | 14-components 2절, 10-exceptions 5절 |
| AC-6 | 복용 줄의 버튼 밖, 먹였어요, 잔소리를 각각 누른다 | 차례로 `onTap`, `onGive`, `onNudge`가 한 번씩 불린다. wait, done, skip, closed에는 먹였어요와 잔소리가 없고, ready에는 잔소리가 없다 | 14-components 2절, 12-motion 2절 누르기 |
| AC-7 | [화면] 갤러리의 복용 줄 쪽을 큰 글자로 본다 | 오른쪽 버튼이 줄 아래로 내려가 꽉 찬 너비가 되고, 글자가 잘리지 않는다 | 14-components 2절 "글자 커짐", 12절 DoseRow `fontScale` |
| AC-8 | TalkBack으로 복용 줄을 읽는다 (Android) | 줄은 약 이름, 반려동물 이름, 예정 시각, 상태(놓침, 먹임, 건너뜀, 기록 가능 시각)를 하나로 읽는다. 잔소리 버튼은 `잔소리`, 먹였어요 버튼은 `먹였어요`로 읽는다. 누를 곳은 모두 44×44dp 이상이다 | `.claude/rules/android.md` 접근성, 14-components 0절 |
| AC-9 | `DoneFold`의 `펼치기`를 누른다 | 접힌 줄 아래에 넘겨받은 내용이 보이고 오른쪽 글자가 `접기`, 화살표가 위로 바뀐다. 다시 누르면 접힌다 | 14-components 4절, 12절 DoneFold |
| AC-10 | [화면] 갤러리의 상태 쪽을 화이트·다크로 본다 | `StatusBadge` kind 7개(done, miss, skip, neutral, accent, info, warn), `InfoBanner` kind 5개(info, warn, miss, accent, neutral, 오른쪽 행동 글자 있음·없음), `ChoiceChip` 꺼짐·켜짐, `Segmented`가 14-components 5절 값대로 보인다 | 14-components 5절, Z5b 배너 |
| AC-11 | `ChoiceChip`, `Segmented`의 칸을 누른다 (Android) | 누른 칸이 켜지고 TalkBack이 선택됨으로 읽는다 | 14-components 5절, `.claude/rules/android.md` 접근성 |
| AC-12 | [화면] 갤러리의 입력 쪽을 화이트·다크·큰 글자로 본다 | `AppTextField`의 기본, 포커스(accent 1.5), 오류(miss 1.5, 경고 아이콘 14 + 13 miss 글자), 잠김(자물쇠, sub 글자), 여러 줄(최소 96), 위 라벨 13/700 sub, 아래 글자 수 12가 Z5·Z5b와 같다. `DoseStepper`, `AppCheck`·`AppRadio`(22, 켜짐 accent, 꺼짐 line 2), `TimeWheel`이 보인다 | 14-components 6절, Z5, Z5b |
| AC-13 | `AppTextField`의 글자 수가 최대를 넘는다 | 글자 수가 `31/30`처럼 넘은 값으로 보이고 miss 색이 된다. 입력은 막지 않는다 | 10-exceptions 1절 "닉네임 31자 이상", Z5 |
| AC-14 | `CodeInput`에 글자를 넣는다 | 6칸에 한 글자씩 보인다. 소문자는 대문자로 바뀌고, 영문과 숫자가 아닌 글자는 들어가지 않고, 6자 뒤의 글자는 버린다. 6칸이 차면 `onComplete`가 그 코드로 한 번 불린다 | 10-exceptions 2절 "코드가 6자리가 아님", 12-motion M12 |
| AC-15 | `CodeInput`이 오류 상태가 된다 | 칸 테두리가 miss가 되고 칸 줄 전체가 0.3초 흔들린다. 동작 줄이기가 켜져 있으면 흔들지 않는다 | 12-motion M12, 0절 동작 줄이기 |
| AC-16 | 갤러리에서 시트를 연다 | sheet 바탕, 위 모서리 28, 손잡이 40×5 line, 안쪽 위 14·좌우 20·아래 34의 시트가 올라온다. 아래로 끌면 닫힌다 | 14-components 7절, 12-motion M5 |
| AC-17 | 갤러리에서 다이얼로그를 열고 바깥을 누른다 | overlay 위에 좌우 28 여백, 모서리 24의 카드가 0.95→1배와 페이드로 0.2초에 나타난다. 바깥을 눌러도 닫히지 않고 버튼을 눌러야 닫힌다 | 14-components 7절, 12-motion "시트·다이얼로그·토스트" |
| AC-18 | [화면] 갤러리의 다이얼로그 쪽을 화이트·다크로 본다 | 아이콘(선택), 제목 19/800, 본문 14.5 sub, 버튼 1개 또는 같은 너비 2개(왼쪽 그만두기)가 Z1과 같다 | Z1, 14-components 7절, 10-exceptions 0절 |
| AC-19 | 갤러리에서 토스트를 띄운다 | 토스트가 아래에서 스프링으로 올라와 3초 뒤 사라진다. 되돌리기가 있으면 5초 동안 보이고 아래 막대가 5초에 걸쳐 줄어든다. 새 토스트를 띄우면 앞 토스트가 바로 바뀐다. 행동 글자를 누르면 그 행동이 불리고 토스트가 닫힌다 | 10-exceptions 0절 토스트, 12-motion "시트·다이얼로그·토스트", M1 ⑤ |
| AC-20 | [화면] 갤러리의 토스트 쪽을 화이트·다크로 본다 | toast 바탕, 모서리 16, 안쪽 14×16, 아이콘 18 + 14/700 toastText, 오른쪽 행동 accent가 Z4와 같다. 갤러리 바닥의 토스트는 탭 바 자리 위 104에 뜬다 | Z4, 14-components 7절 |
| AC-21 | [화면] 갤러리의 틀 쪽을 화이트·다크·큰 글자로 본다 | `AppTopBar`(높이 48, 뒤로·닫기 24, 제목 16.5/700 + 부제 11.5, 오른쪽 accent 글자), `PageTitle`(26/800 + 15 sub), `SectionTitle`(17/800 + 오른쪽 13/700 sub), `ListRow`, `AppCard`, `BottomCTA`가 14-components 8절 값대로 보인다 | 14-components 8절 |
| AC-22 | [화면] 갤러리의 그림 쪽을 화이트·다크로 본다 | `PetAvatar` 8종(선택 시 accent 2.5 링), `MemberAvatar` 8종과 탈퇴 회원(점선 원), `Mascot` 표정 5개, `EmptyState`가 Z7과, `FullScreenError`가 Z6b와 같다 | 14-components 9절, Z7, Z6b, 10-exceptions 8절 |
| AC-23 | 갤러리에서 발도장 효과를 튼다 | 버튼 양옆에 발도장 두 개가 0.1초 차이로 찍히고 0.6초에 사라진다. 동작 줄이기가 켜져 있으면 발도장이 나오지 않는다 | 12-motion 3절 M3b |
| AC-24 | 동작 줄이기를 켜고 버튼을 누르거나 시트·다이얼로그·토스트를 띄운다 | 크기와 이동 대신 0.15초 페이드로 바뀐다 | 12-motion 0절 동작 줄이기, CLAUDE.md 공통 규칙 |
| AC-25 | [문서] 부품 코드를 본다 (Android) | 모든 부품에 화이트·다크 `@Preview`가 있다. 색, 글자, 간격, 모서리, 모션은 토큰만 쓴다. `:core:designsystem`은 `:core:domain`, `:core:data`를 가져오지 않는다. 부품 안의 고정 문구는 `strings.xml`의 iOS와 같은 키로 읽는다 | android/CLAUDE.md 규칙, architecture.md 의존 방향, CLAUDE.md 공통 규칙 |

## AI가 정한 것
- 부품 이름, 값 타입, 필드 이름, 문구 키는 iOS #12의 "AI가 정한 것"과 같다: `DoseRowItem`(`id`, `petIcon`, `petName`, `medicineName`, `timeText`, `state`), `DoseRowState` 7개(wait `availableFromText`, done `memberIcon`·`memberName`·`timeText`, skip `reason`), `TodayHeader`의 `countText`·`statusText`, `SectionTitle`, `TimeWheel`, 문구 키 `dose_give`, `dose_nudge`, `dose_wait_from`, `dose_wait_record`, `dose_missed`, `badge_done`, `badge_skip`, `badge_miss`, `fold_expand`, `fold_collapse`, `common_back`, `common_close`. `DoseRowState`는 `sealed interface`다.
- 부품 하나에만 쓰는 값은 iOS `ComponentMetrics.swift`와 같은 이름과 값으로 `ComponentMetrics.kt`(`ComponentSize`, `ComponentInset`, `ComponentMotion`)에 둔다. dev-kit 토큰 파일은 고치지 않는다.
- 갤러리는 `core/designsystem/src/debug`에, 가족 탭의 진입과 실행 인자 처리는 `app/src/debug`에 둔다. `app/src/release`에는 같은 이름의 빈 진입(`GalleryHost`는 내용만 그림, `GalleryEntry`는 아무것도 그리지 않음)을 둔다. iOS의 `#if DEBUG`와 같은 뜻이다(AC-2).
- 갤러리는 `RootScreen`을 감싼 `GalleryHost`가 탭 바 위에 그린다. 아래의 `RootScreen`은 그대로 남아 닫으면 가족 탭으로 돌아온다(AC-1). 갤러리 안에서 쪽을 열고 닫는 것은 갤러리의 상태이고, 시스템 뒤로 가기는 쪽 → 목록 → 갤러리 닫기 순서다.
- 실행 인자는 인텐트 추가 값이다: `--es gallery <쪽>`, `--ez galleryBottom true`, `--ez galleryOpen true`. 뜻과 쪽 이름 9개(`Today`, `DoseRow`, `Buttons`, `Status`, `Inputs`, `Dialogs`, `Toasts`, `Frames`, `Images`)와 스크린샷 이름 `Gallery-<쪽>`은 iOS와 같다.
- 시트와 다이얼로그는 화면 전체 창(`Dialog`, 기본 어둡게 끔, edge-to-edge) 안에 직접 그린다. 12절의 `ModalBottomSheet`는 끌어 닫기 기준이 M5(30%, 속도 700)와 다르고 iOS(#12)가 직접 그린 시트와 모양을 맞추기 어려워 쓰지 않는다. 창을 쓰면 어디에서 띄워도 탭 바를 덮고 TalkBack이 아래 화면을 읽지 않는다. 모음 티켓에 적는다.
- 시트의 바깥 누름과 시스템 뒤로 가기는 시트를 닫는다. 다이얼로그는 바깥 누름과 시스템 뒤로 가기에 닫히지 않는다(14-components 7절 "바깥 눌러 닫히지 않음"을 뒤로 가기에도 같게 한다. 남에게 알림이 가는 확인이라서). 
- 다이얼로그 버튼은 타입으로 2개까지만 받는다(`AppDialogActions.Single`, `AppDialogActions.Pair`). 아이콘은 `AppDialogIcon.Member`, `Pet`, `Symbol`이다.
- 토스트는 `ToastState`가 하나만 들고, 새 토스트가 오면 앞 토스트의 타이머를 취소하고 바꾼다. 되돌리기는 5초, 없으면 3초다. 타이머는 `ToastHost`의 코루틴 범위에서 돈다. TalkBack은 토스트를 `liveRegion`(Polite)으로 읽는다.
- 큰 글자 판정은 `LocalDensity.current.fontScale >= 1.3`이다(12절 "Android `fontScale`"). 1.3은 `scripts/shot.sh`의 큰 글자 값이다.
- `TimeWheel`은 `LazyColumn` + 스냅 휠 세 개(오전/오후, 시 1~12, 분 0~59)다(12절). 값은 `java.time.LocalTime`이다. iOS는 시스템 `DatePicker`라 `Date`와 가족 시간대를 받지만, Android 휠은 시각만 다뤄 시간대가 필요 없다. 고를 수 있는 범위는 #22의 Android 짝이 더한다.
- `DoneFold`의 펼침은 `AnimatedVisibility`(동작 줄이기면 페이드)다(12절).
- `Mascot(mood, size, sticker)` 부품을 더한다(12절 `Mascot(MascotMood.Sad, 110.dp)`). #13에는 그림 이름만 있다.
- 이 티켓의 변경은 1,000줄을 넘는다(collaboration.md 권장). iOS #12와 같은 이유로 나누지 않고, 커밋을 부품 묶음마다 나눈다.
