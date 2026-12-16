---
paths:
  - "ios/**/*.swift"
  - "ios/project.yml"
---

# iOS 코드 규칙

`ios/CLAUDE.md`의 규칙을 먼저 따른다. 이 파일은 리뷰어가 대어 보는 코드 규칙이다. 구조는 `docs/architecture.md`에 있다.

## 동시성 (Swift 6)
- 작업하는 사람은 Swift 6 언어 모드와 엄격한 동시성 검사를 **반드시** 켜야 한다(`SWIFT_VERSION: 6`, 경고를 오류로).
- 뷰모델과 화면 상태를 바꾸는 코드는 `@MainActor`에 **반드시** 있어야 한다.
- 작업하는 사람은 `@unchecked Sendable`, `nonisolated(unsafe)`를 **절대** 써서는 안 된다. 꼭 필요하면 그 줄에 이유를 주석으로 적고 PR 본문에 적는다.
- 작업하는 사람은 `DispatchQueue`, `Thread.sleep`, 완료 핸들러 대신 async/await를 **반드시** 써야 한다.
- 화면이 시작한 비동기 작업은 `.task {}` 수정자로 **반드시** 시작해야 한다. 화면이 사라지면 취소된다.
- 화면을 떠나도 끝나야 하는 작업은 `// lint: task-ok <이유>`를 적고 `Task {}`로 시작**할 수 있다**(#71).
- 뷰모델이 직접 만든 `Task`는 프로퍼티로 들고, 다시 시작하거나 화면이 사라질 때 **반드시** 취소해야 한다.
- 긴 작업은 `Task.checkCancellation()`이나 `Task.isCancelled`로 취소를 **반드시** 확인해야 한다.

## 상태
- 뷰모델은 `@Observable`과 `@MainActor`를 **반드시** 붙여야 한다. `ObservableObject`, `@Published`를 **절대** 써서는 안 된다.
- 화면이 뷰모델을 만들면 `@State`로 **반드시** 들어야 한다.
- 관찰할 필요가 없는 프로퍼티(작업 핸들, 의존성)에는 `@ObservationIgnored`를 **반드시** 붙여야 한다.
- 화면 상태는 뷰모델 하나가 **반드시** 가져야 한다. 같은 값을 화면의 `@State`와 뷰모델에 나눠 두지 않는다.
- 클로저에서 `self`를 들고 오래 사는 경우(`Task`, 타이머, 알림 구독)는 `[weak self]`로 순환 참조를 **반드시** 막아야 한다.

## 화면과 성능
- 작업하는 사람은 `body` 안에서 정렬, 거르기, 날짜 계산, 문자열 조합을 **절대** 해서는 안 된다. 뷰모델이 계산한 값을 읽는다.
- 목록은 `LazyVStack`이나 `List`와 안정된 `id`(모델의 ID)를 **반드시** 써야 한다. `id: \.self`를 바뀌는 값에 쓰지 않는다.
- 작업하는 사람은 `AnyView`를 **절대** 써서는 안 된다. `@ViewBuilder`나 `some View`를 쓴다.
- 작업하는 사람은 큰 화면을 바뀌는 값끼리 묶은 작은 뷰로 나누는 것을 **권장한다**. 읽은 값이 바뀐 뷰만 다시 그린다.
- 모션은 `Motion`의 값만 쓰고, `accessibilityReduceMotion`이 켜지면 페이드로 **반드시** 바꿔야 한다.

## 접근성
- 누를 수 있는 것은 최소 44×44pt이고 `accessibilityLabel`이 **반드시** 있어야 한다. 그림만 있는 버튼도 같다.
- 장식 그림은 `accessibilityHidden(true)`를 **반드시** 붙여야 한다.
- 작업하는 사람은 고정 글자 크기와 `lineLimit(1)`로 Dynamic Type을 **절대** 막아서는 안 된다.

## 오류와 데이터
- 작업하는 사람은 `try!`, 강제 언래핑(`!`), `fatalError`를 앱 코드에 **절대** 써서는 안 된다. 테스트와 프리뷰는 예외다.
- 작업하는 사람은 `catch`에서 오류를 **절대** 버려서는 안 된다. `AppError`로 바꿔 화면 상태에 반영한다.
- 모델은 `struct`, `Sendable`, `Codable`, `Equatable`이고 필드 이름은 Android와 **반드시** 같아야 한다.
- 날짜는 `Date`와 가족 시간대(`Asia/Seoul`)의 `Calendar`로 다루고, 현재 시각은 주입한 `AppClock`(YakCore)에서 **반드시** 읽어야 한다. `Date()`를 앱 코드에서 직접 부르지 않는다.

## 보안
- 토큰은 `KeychainStore`만 **반드시** 읽고 써야 한다. `UserDefaults`, 파일, 로그에 **절대** 남겨서는 안 된다.
- 작업하는 사람은 `print`를 **절대** 써서는 안 된다. `Logger`(OSLog)를 쓰고, 사용자 값은 `privacy: .private`로 **반드시** 가려야 한다.
- 작업하는 사람은 `Info.plist`에 `NSAllowsArbitraryLoads`를 **절대** 켜서는 안 된다.

## 이름과 파일
- 화면은 `Features/<기능>/<화면>Screen.swift`, 뷰모델은 `<화면>ViewModel.swift`다. 이름은 Android와 **반드시** 같아야 한다.
- 파일 하나에 공개 타입 하나를 두는 것을 **권장한다**.
- 모든 화면과 부품은 화이트·다크 `#Preview`를 **반드시** 둬야 한다.
