# Plan: iOS 오늘 목록과 먹였어요

- 상태: 승인
- spec: `docs/spec/21-ios-today-list.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `shared/time-rules-cases.json`에 `tomorrowDawn`, `nextRefresh` 사례를 더하고 `TimeRules.isTomorrowDawn`, `lateNightFrom`, `nextRefresh`를 만든다 (TDD) | AC-22, AC-24, AC-30 (밤 10:59:59·11:00, 0:59·1:00, 오늘의 0:30, 복용 경계 넷과 밤 11시·자정) |
| 2 | YakCore `KoreanTime`, `DoseAmount` (TDD) | AC-1 날짜, AC-5 시각과 양(`오전 0:30`, `낮 12:00`, `오후 7:00`, `0.5정`, `2ml`) |
| 3 | 목: 내일 복용, `MockScenario` 넷, `TodayRepository`, `TodaySnapshot` (TDD) | AC-16·AC-17의 오류 변환, AC-24·AC-25의 내일 복용, 시나리오마다 오늘 복용의 상태 |
| 4 | App `TodayContent`(스냅숏과 지금 시각 → 머리 영역, 배너, 접힌 줄, 묶음, 내일 새벽, 끝 안내의 값) (TDD) | AC-1~AC-10, AC-24~AC-26 |
| 5 | App `TodayViewModel`: 불러오기, 먹였어요, 되돌리기, 실패의 되돌림, 다시 시도, 중복 막기, cheer 5초, 다음 경계 시각의 다시 불러오기, 가족 바꿈 (TDD, 가짜 ApiClient·고정 시계·주입한 기다림) | AC-3, AC-11~AC-18, AC-20(마지막 약 판정), AC-22, AC-23, AC-27, AC-28 |
| 6 | YakDesign `DoneMascotPop`(M3c), `DoseRow`의 배지 크로스페이드·반짝임·발도장 얹기, `TodayHeader`의 숫자 바뀜과 M7 크로스페이드, 동작 줄이기 판정 (판정 함수는 TDD) | AC-19, AC-20, AC-21 |
| 7 | 화면 `TodayScreen`(목록, 배너 펼침 M8, 내일 새벽 구역, 빈 상태, 오류 화면, 토스트 요청, `scenePhase`), `MainView`·`RootView` 연결, 문구 키, 디버그 실행 인자 `-YakScenario`·`-YakNow` | AC-4, AC-7, AC-22, AC-23, AC-26, AC-27, UI 테스트: 먹였어요 → 토스트 → 되돌리기 |
| 8 | 스크린샷 5개 화면 × 화이트·다크·큰 글자, 시안과 맞춤 | AC-31 |
| 9 | 로그 검색, `scripts/check.sh` | AC-29 |

## 구조
```
ios/
  App/
    Features/Today/TodayScreen.swift         머리 영역, 배너, 목록, 내일 새벽, 빈 상태, 오류. scenePhase와 .task로 불러오기
    Features/Today/TodayViewModel.swift      @Observable @MainActor. 상태(loading, failed, loaded), 낙관적 기록과 되돌림, 경계 시각 Task
    Features/Today/TodayContent.swift        TodaySnapshot + now + 낙관적 기록 → 화면 값(순수 함수)
    Features/Today/TodayText.swift           문구 키를 읽는 글자 조합
    Flow/AppDependencies.swift               TodayRepository, -YakScenario, -YakNow, 흘러가는 시계
    Flow/FamilyFlowViews.swift, RootView.swift   가족마다 뷰모델을 들고 오늘 화면에 넘김, 토스트 요청을 ToastCenter에 넘김
  YakKit/Sources/YakCore/
    TimeRules.swift                          isTomorrowDawn, lateNightFrom, nextRefresh
    Time/KoreanTime.swift, Time/ShiftedClock.swift
    Medication/DoseAmount.swift
    Today/TodayRepository.swift, Today/TodaySnapshot.swift
    API/MockData.swift, MockScenario.swift, MockApiClient.swift
  YakKit/Sources/YakDesign/Components/
    DoneMascotPop.swift                      M3c
    DoseRow.swift, TodayHeader.swift         M1 배지·반짝임, M7, 숫자 바뀜
```

- 연결: TodayScreen → TodayViewModel → TodayRepository → ApiClient(Mock). 지금 시각은 `AppClock`, 기다림은 주입한 `sleep`이다.
- 토스트는 `MainView`의 `ToastCenter`가 띄운다. 뷰모델은 토스트 요청을 돌려주고, 뷰모델과 `ToastCenter`를 함께 가진 `MainView`가 `TodayToasts`로 넘긴다. 오늘 탭을 떠나도 토스트가 나온다.
- 부품: #12의 `TodayHeader`, `InfoBanner`, `DoneFold`, `TimeHeader`, `DoseRow`, `StatusBadge`, `PawBurst`, `EmptyState`, `FullScreenError`, `AppToast`
