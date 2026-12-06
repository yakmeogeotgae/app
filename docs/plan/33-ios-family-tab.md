# Plan: iOS 가족 탭, 초대 코드, 구성원, 내보낸 사람

- 상태: 승인
- spec: `docs/spec/33-ios-family-tab.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | YakCore 모델과 API: `FamilyMember`, `BannedMember`, `ApiClient` 함수 여섯, `MockApiClient`(권한 403·404·409, 만료 nil, 새 코드, 차단 날짜, 처방 빈 목록), 시드(아이콘, 민수, 참여 시각), `simulateFreshFamily`, `simulateInvite` (TDD) | 목 members(가족장 표시, 참여 시각), invite(만료 nil, 구성원 403), createInvite(형식, 24시간, 이전 코드 확인 404), removeMember(성공 뒤 차단·안내, 자신 409, 남 403, 없는 사람 404), bans·unban(목록, 날짜, 404) |
| 2 | YakCore `InviteCountdown` (TDD) | AC-3(시·분, 올림, 1시간 경계, 다음 바뀌는 시각), AC-4(만료) |
| 3 | YakCore `FamilyOverview`, `FamilyRepository`의 가족 탭 함수 (TDD) | AC-10(가족장 아님: 코드·차단 요청 안 함), AC-11(가족장 먼저, 나), AC-17(별 뺌, 약 수), AC-20(별 수, 내보낸 수), 오류 변환 |
| 4 | App `FamilyViewModel` (TDD, 시계·대기 주입) | AC-2~AC-10, AC-12~AC-16, AC-18, AC-20, AC-23, AC-24(가족이 바뀌면 다시 불러옴) |
| 5 | App `BlockedViewModel` (TDD) | AC-21, AC-22, AC-23 |
| 6 | 화면 `FamilyScreen`, `MemberMenuSheet`, `BlockedScreen`, 다이얼로그 셋, `AppFlow.familyTabPath`, 가족 탭의 반려동물 등록, 문구 키, 디버그 실행 인자 | AC-1, AC-11, AC-13, AC-19, UI 테스트: 가족 탭 → 내보낸 사람 → 차단 풀기, 가족 탭 → 등록 → 가족 탭 |
| 7 | 스크린샷 6개 화면 × 화이트·다크·큰 글자, 시안과 맞춤 | AC-26 |
| 8 | 로그 검색, `scripts/check.sh` | AC-25 |

## 구조
```
ios/
  App/
    Flow/AppFlow.swift                   familyTabPath: [FamilyTabRoute]. 지금 가족이 바뀌면 비운다
    Flow/FamilyTabRoute.swift            blocked, petRegister
    Flow/FamilyTabStack.swift            가족 탭의 NavigationStack과 경로 화면
    Flow/AppDependencies.swift           실행 인자(family, familyNew, memberMenu, blocked, -YakDialog), 공유·복사
    RootView.swift                       가족 탭에 지금 가족과 가족 바꾸기를 넘긴다
    Features/Family/FamilyScreen.swift, FamilyViewModel.swift
    Features/Family/InviteCard.swift              초대 코드 카드(코드 있음, 없음, 만료)
    Features/Family/MemberMenuSheet.swift
    Features/Family/BlockedScreen.swift, BlockedViewModel.swift
    Features/Family/PetRegisterScreen.swift       뒤로 가기와 `나중에 할게요`를 고른다
  YakKit/Sources/YakCore/
    Model/FamilyMember.swift, BannedMember.swift
    Family/FamilyOverview.swift, InviteCountdown.swift, FamilyRepository.swift
    API/ApiClient.swift, MockApiClient.swift, MockData.swift
```

- 연결: FamilyScreen → FamilyViewModel → FamilyRepository → ApiClient(Mock). 뷰모델은 이동을 `AppFlow`에, 클립보드와 공유는 주입한 클로저에 요청만 한다.
- 다이얼로그와 시트: `FamilyViewModel`의 `dialog`(`kick`, `newCode`), `menuMember` 값을 화면이 `.appDialog`, `.appSheet`로 띄운다. 토스트는 `ToastCenter`다.
- 부품: #12의 `AppButton`(primary, secondary, kakao, ghost, danger), `ListRow`, `MemberAvatar`, `PetAvatar`, `StatusBadge`(accent, crown), `InfoBanner`, `EmptyState`, `FullScreenError`, `AppTopBar`, `.appSheet`, `.appDialog`, `ToastCenter`
