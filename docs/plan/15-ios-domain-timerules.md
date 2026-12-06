# Plan: iOS 모델, TimeRules, Josa, 목 API

- 상태: 승인
- spec: `docs/spec/15-ios-domain-timerules.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `shared/time-rules-cases.json`에 사례 더하기(00:30 내일 새벽, `afterCancel` 21:00:59, `skip`, `cancel`, `nudgeCooldown`, 사례마다 정책 ID) | AC-1~AC-7의 사례가 파일에 있다 |
| 2 | `AppClock`, `SystemClock`, `FixedClock`, `LocalDate`, `LocalTime`, `YakJSON` (TDD) | AC-25(날짜, 시각, 일시의 읽기·쓰기, 오프셋 있는 문자열 거절) |
| 3 | `TimeRules` (TDD, 사례 파일을 읽는 `@Test(arguments:)`) | AC-1~AC-7(사례 파일 전체), AC-8(기기 시간대를 바꾼 계산기와 같은 결과) |
| 4 | `Josa` (TDD) | AC-9, AC-10 |
| 5 | 모델: `Member`, `Family`, `Pet`, `Medication`, `Prescription`, `RepeatRule`, `DoseTime`, `Dose`, `DoseRecord`, `Invite` (TDD: JSON 읽기) | AC-25(`Dose`, `Prescription`의 JSON), `Member.isWithdrawn` |
| 6 | `ApiClient`, `ApiError`, `MockApiClient`의 읽기와 목 데이터 (TDD) | AC-11, AC-12, AC-24 |
| 7 | `MockApiClient`의 기록, 건너뛰기, 취소 (TDD) | AC-13~AC-18 |
| 8 | `MockApiClient`의 잔소리와 약 삭제 (TDD) | AC-19~AC-23 |
| 9 | 의존 확인과 `scripts/check.sh` | AC-26(import 검색, `Date()` 검색) |

## 구조
```
shared/time-rules-cases.json                 사례 (두 앱이 읽음)
ios/YakKit/
  Sources/YakCore/
    Time/AppClock.swift                      AppClock, SystemClock, FixedClock
    Time/FamilyCalendar.swift                Asia/Seoul 달력
    Time/LocalDate.swift, LocalTime.swift    날짜, 하루 중 시각
    TimeRules.swift                          enum TimeRules, DoseRowTiming
    Josa.swift                               enum Josa
    Model/Member.swift, Family.swift, Pet.swift, Medication.swift,
          Prescription.swift, RepeatRule.swift(Weekday), Dose.swift, DoseStatus.swift, Invite.swift
    API/ApiClient.swift                      protocol ApiClient: Sendable
    API/ApiError.swift                       ApiError, ApiConflict, NudgeWait, NudgeResult
    API/YakJSON.swift                        서버 시각 형식의 encoder, decoder
    API/MockApiClient.swift                  actor MockApiClient (AppClock, 지금 회원)
    API/MockData.swift                       콩이네 시드 (오늘 날짜를 받아 만든다)
  Tests/YakCoreTests/
    TimeRulesCases.swift                     #filePath로 shared/time-rules-cases.json 읽기
    TimeRulesTests.swift, JosaTests.swift, ModelCodingTests.swift,
    MockApiClientReadTests.swift, MockApiClientRecordTests.swift, MockApiClientNudgeTests.swift
    Support/MutableClock.swift               테스트용 시계 (잔소리 대기)
```

- 의존: YakCore → Foundation. MockApiClient → TimeRules (목이 서버의 판정을 흉내 낸다).
- 사례 파일의 시각은 기준일(2026-12-04, 서울)에 붙여 읽는다. `+1d`, `-1d`는 기준일의 다음 날, 전날이다.
