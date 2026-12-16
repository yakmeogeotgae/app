# Plan: iOS 복용 시트, 건너뛰기, 기록 취소, 동시 기록

- 상태: 승인
- spec: `docs/spec/22-ios-dose-sheet.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | YakCore `TodayRepository.skip`, 목 시나리오 `conflictGiven`·`conflictSkipped` (TDD) | AC-8의 사유, AC-16의 오류 변환, AC-17·AC-18의 409 |
| 2 | App `DoseSheetContent`(복용과 지금 시각 → 시트의 머리, 행, 안내), 다이얼로그의 글자 (TDD) | AC-1~AC-3, AC-10~AC-14, AC-17·AC-18·AC-20·AC-21의 글자 |
| 3 | `TodayViewModel`: 시트 상태, 건너뛰기, 취소, 409·그사이 바뀜·자정의 다이얼로그, 다시 시도 (TDD) | AC-4, AC-7, AC-8, AC-15~AC-18, AC-20~AC-23 |
| 4 | `TodayContent` 건너뜀 줄의 사람과 시각, YakDesign `DoseRow` (TDD) | AC-9 |
| 5 | YakDesign `AppDialog`의 흔들림(M4), 시트의 행 부품 | AC-19 |
| 6 | 화면 `DoseActionSheet`, `SkipSheet`, `DoseRecordSheet`, `MainView`에 시트와 다이얼로그 연결, 문구 키. UI 테스트: 건너뛰기 → 줄 누름 → 취소 | AC-1, AC-5, AC-6, AC-10, AC-19 |
| 7 | 스크린샷과 시안 맞춤 | AC-25 |
| 8 | 로그 검색, `scripts/check.sh` | AC-24 |

## 구조
```
ios/
  App/
    Features/Today/TodayViewModel.swift   sheet(복용 ID와 종류), dialog, skip, cancel, 실패 처리
    Features/Today/DoseSheetContent.swift 시트와 다이얼로그의 값(순수 함수)
    Features/Today/DoseSheets.swift       R0, R2, 기록 시트
    Flow/FamilyFlowViews.swift            appSheet, appDialog를 탭 바 바깥에 단다
  YakKit/Sources/YakCore/
    Today/TodayRepository.swift, API/MockScenario.swift, API/MockApiClient.swift
  YakKit/Sources/YakDesign/Components/
    AppDialog.swift(흔들림), DoseRow.swift(건너뜀 줄)
```

- 연결: DoseRow onTap → TodayViewModel.sheet → MainView의 `appSheet` → 행의 Action → TodayViewModel → TodayRepository → ApiClient.
- 시트 하나 안에서 복용 시트와 건너뛰기 시트의 내용을 바꾼다. 다이얼로그는 시트를 닫고 띄운다.
