# Plan: Android 모델, TimeRules, Josa, 목 API

- 상태: 승인
- spec: `docs/spec/16-android-domain-timerules.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 버전 카탈로그에 직렬화·코루틴 더하기, `:core:domain`·`:core:data`의 빌드 설정, 사례 파일 경로의 시스템 속성 | 빌드가 된다 |
| 2 | `FamilyCalendar`, 일시·날짜·시각 직렬화기, `YakJSON` (TDD) | AC-25(일시, 날짜, 시각의 읽기·쓰기, 오프셋 있는 문자열과 범위 밖 값의 거절) |
| 3 | `TimeRules`, `DoseRowTiming` (TDD, 사례 파일 전체를 도는 테스트) | AC-1~AC-7(사례 파일 전체), AC-8(기기 시간대를 뉴욕, 키리티마티로 바꾼 결과가 서울과 같다) |
| 4 | `Josa` (TDD) | AC-9, AC-10 |
| 5 | 모델 (TDD: JSON 읽기) | AC-25(`Dose`, `Prescription`, `RepeatRule` 네 가지의 JSON), `Member.isWithdrawn`, `DoseUnit` 9개 |
| 6 | `ApiClient`, `ApiError`, `MockApiClient`의 읽기와 `MockData` (TDD) | AC-11, AC-12, AC-24 |
| 7 | `MockApiClient`의 기록, 건너뛰기, 취소 (TDD) | AC-13~AC-18 |
| 8 | `MockApiClient`의 잔소리와 약 삭제 (TDD) | AC-19~AC-23 |
| 9 | 의존 확인과 `scripts/check.sh` | AC-26(`import android`, `compose`, `now()` 검색) |

## 구조
```
android/gradle/libs.versions.toml               kotlinx-serialization-json, kotlinx-coroutines-core·test, kotlin-serialization 플러그인
android/core/domain/  (kotlin jvm + serialization)
  src/main/java/app/yakmeogeotgae/core/domain/
    time/FamilyCalendar.kt                      Asia/Seoul, 날짜↔일시 변환
    json/ServerDateTime.kt                      Instant, LocalDate, LocalTime 직렬화기
    json/YakJSON.kt                             Json 설정
    TimeRules.kt                                object TimeRules, enum DoseRowTiming
    Josa.kt                                     object Josa, enum Particle
    model/Member.kt, Family.kt, Pet.kt, Medication.kt(DoseUnit), Prescription.kt(DoseTime),
          RepeatRule.kt(Weekday), Dose.kt(DoseRecord, DoseRecordKind), DoseStatus.kt, Invite.kt
  src/test/java/app/yakmeogeotgae/core/domain/
    TimeRulesCases.kt                           시스템 속성의 사례 파일을 읽음
    TimeRulesTest.kt, TimeRulesDeviceTimeZoneTest.kt, JosaTest.kt, YakJSONTest.kt, ModelCodingTest.kt
android/core/data/  (android library + serialization)
  src/main/java/app/yakmeogeotgae/core/data/api/
    ApiClient.kt                                interface ApiClient, NudgeResult
    ApiError.kt                                 ApiError, ApiConflict, NudgeWait
    MockApiClient.kt                            Mutex, Clock, 지금 회원
    MockData.kt                                 콩이네 시드 (오늘 날짜를 받아 만든다)
  src/test/java/app/yakmeogeotgae/core/data/api/
    MockApiClientReadTest.kt, MockApiClientRecordTest.kt, MockApiClientNudgeTest.kt
    support/MutableClock.kt, DesignTime.kt, ExpectError.kt
```

- 의존: `:core:data` → `:core:domain`. `MockApiClient` → `TimeRules` (목이 서버의 판정을 흉내 낸다).
- 사례 파일의 시각은 기준일(2026-12-04, 서울)에 붙여 읽는다. `+1d`, `-1d`는 기준일의 다음 날, 전날이다.
