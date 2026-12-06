# ADR-0001: iOS는 SwiftUI, Android는 Compose로 따로 만든다

- 상태: 승인

## 상황
가족 안에서 iPhone과 Android를 섞어 쓰고, MVP는 두 앱이 함께 나가야 한다. MVP 다음에 홈 화면 위젯, Apple Watch, 갤럭시 워치(Wear OS), 잠금 화면 실시간 표시를 붙인다(`docs/04-native-spec.md` 11절).

## 결정
iOS는 Swift + SwiftUI, Android는 Kotlin + Jetpack Compose로 각각 만든다(2026-12-06, 명세의 결정). 두 앱의 화면과 동작은 같게 하고, 이름을 맞춰 한 앱의 코드를 보고 다른 앱으로 옮긴다.

## 이유
- 위젯(WidgetKit, Glance), 워치(watchOS, Wear OS), Live Activity는 네이티브 API다. 크로스 플랫폼이면 이 부분을 결국 네이티브로 다시 짠다.
- 핵심 규칙(TimeRules)은 두 앱이 같은 사례 파일(`shared/time-rules-cases.json`)로 확인해, 두 벌로 짜는 위험을 테스트로 막는다.
- AI가 구현을 맡아, 두 벌을 짜는 사람의 비용이 크게 줄었다.

## 근거 자료
- LY Corp, 데마에칸 앱을 네이티브로 다시 만든 Recode 프로젝트 (Android는 Compose + MVVM): https://techblog.lycorp.co.jp/en/recode_project
- 같은 회사가 Flutter를 거쳐 다시 바꾼 기록: https://techblog.lycorp.co.jp/en/demaecan-3rd-recode-react-native-to-flutter
- 우아한형제들, 주문접수 채널에 Flutter를 도입하며 고민한 것: https://techblog.woowahan.com/24337/

## 버린 대안
- Flutter, React Native: 화면 한 벌로 빠르지만 위젯과 워치는 네이티브로 따로 짜야 하고, 디자인의 직접 그린 부품을 플랫폼 기본 동작(뒤로 밀기, 접근성 글자 크기)과 맞추는 비용이 든다.
- Kotlin Multiplatform으로 핵심 로직 공유: 로직 한 벌의 이점이 있지만 iOS 빌드와 디버깅이 복잡해지고, 공유할 로직이 TimeRules, Josa, 모델 정도로 작다.

## 다시 볼 때
- 두 앱의 TimeRules 테스트 결과가 자주 어긋날 때 (KMP로 `core:domain` 공유 검토)
