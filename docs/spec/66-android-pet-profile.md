# Spec: Android 반려동물 프로필, 별로 보내기, 별이 된 아이들

- 상태: 승인
- 티켓: #66
- 관련: `policy/pet.md` PET-2·3·5~10, `design/10-exceptions-and-copy.md` 3절·7절, 화면 G3-PetProfile·G7-StarPets·Z2-RxPetDialogs, iOS 짝 `docs/spec/64-ios-pet-profile.md`, 앞 티켓 `docs/spec/35-android-family-tab.md`

## 목표
Android 앱이 iOS 앱(#64)과 같은 모양과 동작으로 반려동물 프로필, 별로 보내기, 별이 된 아이들을 만든다.

## 범위
- 할 것: G3, G7, Z2의 반려동물 다이얼로그, 가족 탭의 반려동물 줄과 `별이 된 아이들` 줄 연결, `core:data`의 API(`updatePet`, `deletePet`, `starPet`, `unstarPet`)와 목
- 안 할 것:
  - 별이 된 아이의 지난 기록 화면: `지난 기록 보기`를 보여 주고 누르면 아무것도 하지 않는다(#97).
  - 실제 API(#44)
- 먼저 필요: #35, #64

## 수용 기준
`docs/spec/64-ios-pet-profile.md`의 AC-1~AC-17을 Android 앱이 **반드시** 그대로 만족해야 한다. 근거는 그 표의 근거다. 다른 것은 아래뿐이다.

| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-18 | G3나 G7에서 시스템 뒤로 가기를 누른다 | 앱 바 뒤로 가기와 같이 앞 화면으로 돌아간다 | 공통 규칙(플랫폼 기본) |
| AC-19 | 저장, 삭제, 보내기가 그 화면을 떠난 뒤에 끝난다 | 그새 연 다른 화면을 닫지 않는다 | #116 |

## 데이터와 API
`docs/spec/64-ios-pet-profile.md`의 `데이터와 API`를 이름 그대로 쓴다.

## AI가 정한 것
- `docs/spec/64-ios-pet-profile.md`의 "AI가 정한 것"을 그대로 따른다.
- 문구의 `strings.xml` 키는 iOS `Localizable.xcstrings`의 키와 같게 둔다(`docs/architecture.md`).
- AC-6으로 약 상세를 연 뒤 가족 탭을 고르면 Android 앱은 프로필을 다시 연다. iOS 앱은 가족 탭의 경로가 남아 같은 화면을 보여 준다. 저장하지 않은 입력은 남지 않는다.
- 새로 읽은 약 목록에 그 약이 없으면(오프라인 등) Android 앱은 상세를 열지 않고 `인터넷 연결을 확인해 주세요` 토스트를 보인다.
