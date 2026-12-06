# ADR-0004: Android 화면은 UiState 하나와 Action의 MVVM으로 만든다

- 상태: 승인

## 상황
Compose 화면의 상태 관리 방식을 정해야 한다. 선택지는 MVVM, MVI 라이브러리(Orbit), MVP다. iOS(ADR-0003)와 구조를 맞춰야 한다.

## 결정
- 화면마다 `XxxScreen(viewModel)`과 상태만 받는 `XxxContent(state, onAction)`을 둔다.
- `XxxViewModel`(Hilt)은 `StateFlow<XxxUiState>` 하나를 내보내고 `onAction(XxxAction)`으로 행동을 받는다. 한 번만 일어나는 일(토스트, 화면 이동)은 `Channel` 기반 `Flow`로 보낸다.
- 화면은 `collectAsStateWithLifecycle()`로 상태를 받는다.
- MVI 라이브러리는 쓰지 않는다.

## 이유
- Android 공식 아키텍처 가이드는 UI 상태를 아래로, 이벤트를 위로 보내는 단방향 데이터 흐름과 ViewModel의 상태 보유를 권장한다. UiState 하나와 Action은 MVI의 이점(예측 가능한 상태)을 라이브러리 없이 얻는다.
- `XxxContent`가 상태만 받아 화이트·다크 `@Preview`와 UI 테스트를 쉽게 만든다.
- iOS 뷰모델과 같은 이름의 상태와 행동을 둬서 AI가 iOS 코드를 그대로 옮길 수 있다. 카카오페이는 Android와 iOS의 구조를 비슷하게 맞추는 것을 원칙으로 삼았다.
- 배민 Android는 계층을 나눈 덕분에 Domain을 그대로 두고 Presentation만 새로 짜 2주 만에 새 서비스를 냈다. 계층과 화면 상태를 나누는 이 구조가 같은 이점을 준다.

## 근거 자료
- Android, 앱 아키텍처 가이드: https://developer.android.com/topic/architecture
- 카카오페이, 사장님플러스 앱 아키텍처 전환 이후에 대하여: https://tech.kakaopay.com/post/ifkakao2024-architecture-migration-for-ceo-app/
- 우아한형제들, 클린 아키텍처와 함께하는 배민앱 (Android): https://techblog.woowahan.com/2602/
- LY Corp, Recode 프로젝트 (Compose + MVVM): https://techblog.lycorp.co.jp/en/recode_project

## 버린 대안
- Orbit MVI: 구조가 명확하지만 라이브러리가 늘고(`android/CLAUDE.md`의 라이브러리 목록 밖) iOS와 모양이 달라진다.
- MVP: Compose의 선언형 상태와 맞지 않는다.

## 다시 볼 때
- 한 화면의 Action이 20개를 넘어 뷰모델이 커질 때 (하위 상태 나누기)
