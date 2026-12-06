# ADR-0006: 모듈은 디자인, 핵심 로직, 데이터의 몇 개로만 나눈다

- 상태: 승인

## 상황
국내 큰 앱은 기능마다 모듈을 나눈다. 앱의 크기와 위젯·워치 계획에 맞는 나눔을 정해야 한다.

## 결정
- iOS: 앱 타깃 + 로컬 Swift 패키지 `YakKit`의 `YakDesign`(토큰, 부품, 갤러리), `YakCore`(모델, ApiClient, Repository, TimeRules, Josa).
- Android: `:app`, `:core:designsystem`, `:core:domain`(순수 Kotlin), `:core:data`.
- 화면(기능)은 앱 타깃 안의 폴더(`Features/<기능>`, `feature/<기능>`)로 나누고 모듈로 나누지 않는다.

## 이유
- 토스는 Swift 100만 줄, 모듈 약 700개에서 같은 계층의 기능끼리 순환 의존이 생겨 Microfeatures로 옮겼다. 카카오뱅크는 197만 줄에서 빌드 시간과 "Argument list too long" 오류 때문에 모듈을 319개로 늘렸다. 두 회사 모두 크기가 모듈화의 이유였다.
- 이 앱은 화면 50개 안팎이라 기능 모듈의 빌드 이득보다 설정 비용이 크다. 카카오페이도 iOS는 빌드 이득보다 복잡도를 줄이려고 서비스 내부 계층을 폴더로만 나눴다.
- UI 없는 핵심 모듈만은 지금 나눈다. 위젯과 워치가 그대로 가져다 쓴다.

## 근거 자료
- 토스, 레고처럼 조립하는 토스 앱 (2023-08-22): https://toss.tech/article/slash23-iOS
- 카카오뱅크, iOS 플랫폼의 모듈화, 왜 필요했을까요? (2023-08-30): https://tech.kakaobank.com/posts/2308-ios-modular-architecture-kwdc2023/
- 카카오페이, 사장님플러스 앱 아키텍처 전환 이후에 대하여: https://tech.kakaopay.com/post/ifkakao2024-architecture-migration-for-ceo-app/

## 버린 대안
- 기능마다 Feature, Interface, Testing, Tests, Example 모듈(Microfeatures): 큰 앱의 빌드와 순환 의존 문제를 풀지만 이 크기에서는 모듈 수만 늘린다.
- 모듈 하나: 위젯과 워치가 UI 코드까지 끌고 온다.

## 다시 볼 때
- 깨끗한 빌드가 CI에서 10분을 넘거나, 화면 폴더끼리 서로 가져오는 일이 생길 때
