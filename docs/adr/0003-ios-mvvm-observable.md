# ADR-0003: iOS 화면은 `@Observable` 뷰모델의 MVVM으로 만든다

- 상태: 승인

## 상황
SwiftUI 화면의 상태 관리 방식을 정해야 한다. 국내 iOS 팀은 RIBs, TCA, MVVM을 쓴다. 앱의 화면은 50개 안팎이고, Android 앱과 구조를 맞춰야 한다.

## 결정
- 화면마다 `XxxScreen` + `XxxViewModel`을 둔다. 뷰모델은 `@Observable`, `@MainActor` 클래스다.
- 뷰모델은 화면 상태를 프로퍼티로 두고, 사용자 행동은 메서드(`onAction` 또는 이름 있는 메서드)로 받는다.
- 외부 아키텍처 라이브러리(TCA, RIBs)는 쓰지 않는다.

## 이유
- 카카오페이 사장님플러스 앱은 RIBs와 TCA를 걷어내고 커스텀 MVVM으로 바꿨다. 목표는 "읽기 쉬운 코드"와 "Android와 구조적으로 유사한 설계"였고, 과도한 프로토콜과 객체 분리가 코드 점핑을 늘렸다고 적었다. 이 앱도 같은 두 목표를 가진다.
- iOS 17의 Observation(`@Observable`)은 읽은 프로퍼티만 다시 그려, `ObservableObject`보다 다시 그리기가 적고 보일러플레이트가 적다.
- 외부 라이브러리를 늘리지 않는다(`ios/CLAUDE.md`의 외부 라이브러리 제한).

## 근거 자료
- 카카오페이, 사장님플러스 앱 아키텍처 전환 이후에 대하여 (2024-12-17): https://tech.kakaopay.com/post/ifkakao2024-architecture-migration-for-ceo-app/
- Apple, Observation: https://developer.apple.com/documentation/observation
- 카카오뱅크는 RIBs를 쓴다(대규모 앱, 모듈 319개): https://tech.kakaobank.com/posts/2308-ios-modular-architecture-kwdc2023/

## 버린 대안
- TCA: 상태와 효과를 엄격히 다루고 테스트가 쉽지만, 라이브러리 의존과 학습 비용이 크고 Android와 구조가 달라진다.
- RIBs: 큰 조직의 화면 트리 관리에 맞지만, 이 규모에서는 객체와 프로토콜이 늘어 읽기 어렵다.

## 다시 볼 때
- 화면 사이의 상태 공유가 많아져 뷰모델 사이의 연결이 복잡해질 때
