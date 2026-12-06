# 약먹었개 Claude Code 프롬프트 모음 (v3 · 2026-12-06, 네이티브 SwiftUI + Compose)

## 준비 (한 번만)

1. Mac에 Xcode, Android Studio, XcodeGen(`brew install xcodegen`)을 깔아요. Android Studio에서 에뮬레이터를 하나 만들어 둬요.
2. 이 묶음(zip)을 풀고, 푼 폴더에서 저장소를 만들어요.
   ```
   bash starter/setup.sh ~/dev/yakmeogeotgae-app
   cd ~/dev/yakmeogeotgae-app && git init
   ```
   문서(docs/), 디자인(design/), 토큰 코드와 그림(dev-kit/), CLAUDE.md 3개가 들어가요.
3. 백엔드에서 OpenAPI 문서를 뽑을 수 있으면 `shared/openapi.yaml`로 복사해 둬요. 아직 없으면 2단계에서 목 API로 먼저 가요.
4. 위키를 옆 폴더에 받아 두면 좋아요(`../wiki/policy`). Claude Code가 정책 ID를 직접 찾아봐요.
5. 저장소 맨 위에서 `claude`를 실행하고, 아래 프롬프트를 단계마다 하나씩 붙여 넣어요. 한 단계를 실행해서 눈으로 확인한 뒤에 다음 단계로 가요.

- 단계마다 **iOS 먼저 → 같은 단계 Android**예요. 프롬프트도 `-iOS`와 `-Android` 두 개씩 있어요.
- 한 단계가 끝나면 커밋해요. "지금까지 한 걸 커밋해줘"라고 하면 돼요.

---

## 1단계. 세팅

### 1-iOS
```
CLAUDE.md, ios/CLAUDE.md, docs/04-native-spec.md 2~4절, design/DESIGN.md, design/14-components.md를 읽어줘.
design/screens/App-2-Home.png 와 design/screens/dark/App-2-Home.png 를 열어 디자인을 확인해줘.
ios/ 에 1단계만 해줘.
- XcodeGen project.yml: 앱 이름 약먹었개, 타깃 Yakmeogeotgae, iOS 17, 로컬 패키지 YakKit(YakDesign, YakCore)
- dev-kit/ios/DesignSystem/*.swift → YakKit/Sources/YakDesign/Tokens/, dev-kit/ios/Assets.xcassets → App/Resources/,
  dev-kit/fonts/*.otf → App/Resources/Fonts/ + Info.plist UIAppFonts, design/icon/app-icon-ios-1024.png → AppIcon
- 하단 탭 4개(오늘, 약, 기록, 가족) 뼈대. 탭 바는 14-components.md AppTabBar대로 직접 그려
- 공용 부품: 14-components.md 1~9절 전부 (이름은 12절 표 그대로)
- 부품 갤러리 화면: 모든 부품을 화이트·다크로, DoseRow는 상태 7개 모두. 디버그 빌드에서 가족 탭 오른쪽 위를 길게 누르면 열리게
끝나면 xcodebuild로 빌드하고, 시뮬레이터에서 갤러리 스크린샷을 화이트·다크·큰 글자로 찍어 design/screens/Z*.png와 비교해서 다른 곳을 표로 알려줘. 다음 단계로 넘어가지 마.
```

### 1-Android
```
android/CLAUDE.md를 읽고, ios/에서 만든 1단계를 android/로 옮겨줘.
- Gradle 프로젝트: :app, :core:designsystem, :core:domain(순수 Kotlin), :core:data. 패키지 app.yakmeogeotgae (바꿀 거면 먼저 물어봐)
- dev-kit/android/designsystem/*.kt → core/designsystem, dev-kit/android/res/drawable → core/designsystem/src/main/res/drawable,
  dev-kit/fonts → res/font (pretendard_medium.otf 처럼 소문자), design/icon/android-adaptive-* → 적응형 앱 아이콘
- 하단 탭 4개 뼈대, 공용 부품(이름은 iOS와 같게), 부품 갤러리 화면
- 각 부품 @Preview 화이트·다크
끝나면 ./gradlew assembleDebug 하고, 에뮬레이터 갤러리 스크린샷을 iOS 스크린샷과 나란히 놓고 다른 곳을 표로 알려줘.
```

## 2단계. 도메인, 시간 규칙, 목 API

### 2-iOS
```
docs/04-native-spec.md 7절, 9절을 읽고 YakCore에 2단계를 해줘.
- 모델(임시, shared/openapi.yaml이 있으면 그걸 따름): Member, Family, Pet(species DOG/CAT, icon, starredAt), Medication(name, unit, memo),
  Prescription(petId, medicationId, repeat, times[{time, amount}], startDate, endDate, endedAt),
  Dose(status PENDING/GIVEN/SKIPPED/MISSED, recordedBy, recordedAt, givenAt, skipReason, history[]), Invite(code, expiresAt)
- TimeRules.swift: 7절 표의 규칙. 시간대는 Asia/Seoul. DoseRow 상태(wait/ready/due/miss/closed)도 여기서 계산
- 테스트는 shared/time-rules-cases.json을 읽어서 모든 사례를 돌려줘 (Swift Testing @Test(arguments:))
- Josa.swift (콩이가, 초코를, 보리는) + 테스트
- ApiClient 프로토콜, MockApiClient: 시안 데이터와 같게. 가족 콩이네(태풍=가족장, 누나, 엄마, 아빠), 반려동물 콩이(강아지)·보리(고양이), 별이 된 초코, 약 6개, 오늘 복용 6개
  (design/screens/App-2-Home.png, D1-MedList.png 참고). 목에서도 409(이미 기록), 429(잔소리 대기, 받는 사람별 남은 초), 403(가족장 아님)을 낼 수 있게
끝나면 테스트 결과를 알려줘.
```

### 2-Android
```
YakCore에서 만든 2단계를 Android로 옮겨줘.
- 모델·TimeRules·Josa → core/domain (이름과 필드를 iOS와 똑같이), ApiClient·MockApiClient → core/data
- TimeRules 테스트는 shared/time-rules-cases.json을 읽어서 iOS와 같은 사례를 모두 돌려줘
- 목 데이터는 iOS와 같은 값
끝나면 ./gradlew testDebugUnitTest 결과를 iOS 결과와 나란히 알려줘. 사례 하나라도 결과가 다르면 멈추고 알려줘.
```

## 3단계. 시작하기 (에픽 1, 2)

### 3-iOS
```
docs/04-native-spec.md 5절 에픽 1·2와 6절 흐름대로 iOS 화면을 만들어줘.
화면: H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile, B1-FamilyStart, B4-FamilyName, B3-PetRegister, B2-JoinCode, B5-JoinConfirm, B6-Kicked, B7-FamilySwitch
(design/screens/에서 같은 이름 PNG를 열어 맞춰줘).
입력 오류와 문구는 design/10-exceptions-and-copy.md 1·2·3절을 그대로. 코드 입력 잠금 카운트다운(FAM-21)도.
카카오·Apple 로그인은 지금은 목으로 성공 처리. 마지막으로 본 가족은 App Group UserDefaults에 저장.
화면마다 시뮬레이터 스크린샷을 PNG와 비교해서 맞춰줘.
```

### 3-Android
```
3단계 iOS 화면을 Android로 옮겨줘. 화면·뷰모델 이름은 iOS와 같게, 마지막으로 본 가족은 DataStore.
화면마다 에뮬레이터 스크린샷을 design/screens PNG와 비교해서 맞춰줘.
```

## 4단계. 오늘 (에픽 5)

### 4-iOS
```
오늘 화면을 만들어줘. 화면: App-2-Home, C1-HomeMissed, H5-LateNight, R0-DoseActions, H2-DoseDone, R1-RecordTime, R2-Skip, R3-DoseDetail, App-6-AlreadyGiven, App-6-AlreadySkipped, H4-AllDone.
- 다 챙긴 시각은 DoneFold 한 줄로 접고, 할 일이 있는 시각만 펼친다
- 먹였어요는 확인 없이 바로 기록 + 토스트 5초 되돌리기(= 내 기록 취소)
- 기록 전 시각은 버튼 대신 "오후 9:00부터 기록할 수 있어요"
- 밤 11시 이후엔 내일 새벽(0~1시) 구역
- 409면 App-6 다이얼로그, 흔들림 + Haptic.warning
- 모션은 design/12-motion-and-interactions.md와 design/motion/M1~M8 영상대로. 값은 Motion.swift만
- 완료 효과: 평소엔 발도장(M3b), 그날 마지막 약이면 마스코트(M3c) 후 다 챙김(M7)
- scenePhase가 active가 되거나 경계 시각이 되면 다시 불러오기
문구는 10-exceptions-and-copy.md 5절. 시간 계산은 TimeRules만 쓰고 화면에서 따로 하지 마.
```

### 4-Android
```
4단계 오늘 화면을 Android로 옮겨줘. 모션은 Motion.kt, 햅틱은 rememberHaptic(), 다시 불러오기는 Lifecycle ON_START.
R0 시트는 ModalBottomSheet를 14-components.md AppSheet 모양으로 바꿔서 써줘.
iOS와 같은 상황(먹였어요, 되돌리기, 409, 놓침, 다 챙김)을 두 앱에서 스크린샷으로 비교해줘.
```

## 5단계. 약 탭 (에픽 4)

### 5-iOS
```
약 탭을 만들어줘. 화면: D1-MedList, App-3-AddMedication, D2-MedDetail, D5-Prescribe, D5-PrescribeToday, D6-RxEdit.
- 약 등록 → "등록하고 반려동물에게 걸기"면 바로 D5로
- 처방한 적 있는 약은 이름·단위 잠금(RX-22), 진행 중인 같은 처방은 반려동물 칩 회색(RX-17)
- 시각마다 양 −/+ (0.5 단위, 숫자 탭하면 직접 입력), 같은 시각 금지, 밤 11시 이후 경고
- 처방 수정 안내(내일부터 적용), 끝내기·다시 먹이기·삭제(기록 없을 때만), 약 삭제(가족장, 처방한 적 없을 때만)
문구와 다이얼로그는 10-exceptions-and-copy.md 4절, design/screens/Z2-RxPetDialogs.png.
```

### 5-Android
```
5단계 약 탭을 Android로 옮겨줘. 시각 고르기 휠은 14-components.md대로 직접 만든 휠(Material TimePicker 말고).
```

## 6단계. 잔소리

### 6-iOS
```
C2-NudgeSheet, H3-NudgeCooldown을 만들어줘.
- 나를 뺀 구성원 여러 명 선택, 대기 중인 사람은 회색 + "n분 뒤에 보낼 수 있어요"(서버가 준 남은 초로 카운트다운)
- 준비된 문구 칩 3개(반려동물 이름 넣기) + 직접 쓰기 1~100자, 줄바꿈 금지, 이모지 허용
- 일부만 보낸 경우 토스트로 못 보낸 사람과 남은 분
- 예정 시각 전이거나 이미 처리한 복용에는 종 버튼을 숨김
- 보냄: 종이비행기(M6) + Haptic.light
```

### 6-Android
```
6단계 잔소리를 Android로 옮겨줘.
```

## 7단계. 기록 탭

### 7-iOS
```
App-4-History, App-4-HistoryPet을 만들어줘.
- 월 달력은 직접 만들어(LazyVGrid). 날짜마다 표시 하나: 놓친 복용이 하나라도 있으면 놓침(빨강 !), 모두 먹였거나 건너뛰었으면 완료(초록 체크), 아니면 없음 (DOSE-10)
- 반려동물 칩으로 거르기(기본 전체), 별이 된 반려동물은 빼기(PET-10)
- 날짜를 누르면 그날 복용 목록, 줄을 누르면 R3 복용 상세
- 탈퇴한 회원의 기록은 "탈퇴한 회원" + 점선 아이콘
```

### 7-Android
```
7단계 기록 탭을 Android로 옮겨줘. 달력은 LazyVerticalGrid로 직접.
```

## 8단계. 가족 탭과 설정

### 8-iOS
```
가족 탭과 설정을 만들어줘. 화면: App-5-Family, App-5-FamilyNew, App-5-FamilyMember, G9-MemberMenu, G8-Blocked, G3-PetProfile, G7-StarPets, G1-Settings, G4-MyProfile, G5-NextLeader, G6-Withdraw.
- 가족장만 보이는 것(FAM-9, PET-5, RX-18)은 숨긴다. 가족장이 아니면 "초대 코드는 가족장 OO이 만들고 보내 줘요"
- 초대 코드: 남은 시간, 복사, 카카오톡 공유, 새 코드(확인 다이얼로그)
- 설정의 알림 줄은 휴대폰 알림 설정을 여는 링크만 (앱 안 알림 설정 없음)
- 탈퇴: 가족장이면 다음 가족장 고르기 → 확인 화면
다이얼로그 문구는 10-exceptions-and-copy.md 1·2·3절, design/screens/Z3-FamilyDialogs.png.
```

### 8-Android
```
8단계 가족 탭과 설정을 Android로 옮겨줘. 알림 설정 열기는 Settings.ACTION_APP_NOTIFICATION_SETTINGS.
```

## 9단계. 얼럿과 예외, 모션 다듬기

### 9-iOS
```
10-exceptions-and-copy.md 7·8절과 design/screens/Z4~Z8 보드, 12-motion-and-interactions.md와 design/motion/M1~M13을 보고 마무리해줘.
- 오프라인 띠, 저장 실패 다이얼로그, 서버 오류 전체 화면, 409 그사이 바뀜, 403, 404, 401 다시 로그인, 강제 업데이트, 약관 변경 안내
- 빈 상태 6개
- 알림 권한: 첫 처방 직후 Z6c 시트, 거절했으면 하루 한 번 Z6d "알림이 꺼져 있어요"
- 모든 M 보드를 영상과 똑같이. 동작 줄이기를 켜고 페이드로 바뀌는지 확인
- 각 상황을 목 API로 일으켜 볼 수 있는 디버그 메뉴를 갤러리 화면에 추가
장식 애니메이션은 넣지 마.
```

### 9-Android
```
9단계를 Android로 옮겨줘. Android 13 이상 알림 권한(POST_NOTIFICATIONS)은 Z6c 시트 뒤에 묻고,
시스템 애니메이션을 끈 상태(adb shell settings put global animator_duration_scale 0)에서 페이드로 바뀌는지 확인해줘.
```

## 10단계. 실제 연결과 배포
```
(iOS·Android 같이)
- 카카오 로그인 실제 연결: 두 앱 모두 Kakao SDK
- Apple 로그인: iOS는 AuthenticationServices, Android는 Custom Tabs로 Apple 웹 로그인 → 백엔드 콜백 (백엔드 주소와 Services ID는 내가 알려줄게)
- FCM 연결 (iOS는 APNs 키를 Firebase에 등록). 푸시를 누르면 그 알림의 가족으로 바꾸고 10-exceptions-and-copy.md 6절 표의 화면을 연다
- MockApiClient를 실제 ApiClient로 교체 (shared/openapi.yaml 기준)
- TestFlight와 Play 내부 테스트로 올릴 준비. 비밀 값(GoogleService-Info.plist, google-services.json, 키스토어)은 커밋하지 마
```

## 막혔을 때
```
지금 화면이 design/screens/{화면ID}.png와 어디가 다른지 비교해서 표로 알려주고 맞춰줘.
```
```
같은 화면을 iOS와 Android에서 스크린샷으로 찍어 나란히 비교하고, 다른 곳을 iOS 기준으로 맞춰줘.
```
```
이 동작이 위키 정책 {정책ID}와 맞는지 확인해줘. 다르면 정책대로 고쳐줘.
```

## 나중에 (MVP 다음)
```
docs/04-native-spec.md 11절을 읽고 iOS 홈 화면 위젯(오늘 3/6, 다음 약)을 WidgetKit으로 만들어줘. YakCore를 그대로 쓰고, 앱과 같은 App Group·Keychain 접근 그룹을 써.
```
```
같은 위젯을 Android Glance로 만들어줘.
```
```
Wear OS(갤럭시 워치) 앱을 Compose for Wear OS로 만들어줘. 오늘 목록과 먹였어요만. core:domain, core:data를 그대로 써.
```
