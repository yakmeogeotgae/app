# ADR-0009: 의존성 주입과 네트워크는 플랫폼의 표준 도구를 쓴다

- 상태: 승인

## 상황
의존성 주입과 HTTP 클라이언트를 정해야 한다. 백엔드가 준비되기 전에는 목 API를 쓰고, 나중에 실제 API로 바꿔 끼운다.

## 결정
- iOS: 라이브러리 없이 생성자 주입. 앱 진입점이 `ApiClient`(Live 또는 Mock)와 Repository를 만들고 `Environment`로 넘긴다. 네트워크는 `URLSession` + `Codable` + async/await.
- Android: Hilt. `ApiClient` 인터페이스에 Retrofit 구현과 Mock 구현을 두고 Hilt 모듈에서 고른다. 네트워크는 Retrofit + OkHttp + kotlinx.serialization.
- 두 앱 모두 빌드 설정(iOS 빌드 구성, Android 빌드 변형)으로 Mock과 Live를 고른다.

## 이유
- 명세의 스택이다(`docs/04-native-spec.md` 2절). 외부 라이브러리를 늘리지 않는다.
- 뱅크샐러드 Android는 Koin에서 Hilt로 옮겼다. Hilt는 컴파일 시점에 의존 그래프를 확인해 실행 중 오류를 줄인다.
- iOS 앱의 의존 그래프는 작아 컨테이너 없이 생성자로 충분하다.

## 근거 자료
- 뱅크샐러드, 안드로이드 앱에서 Koin 걷어내고 Hilt로 마이그레이션하기: https://blog.banksalad.com/tech/migrate-from-koin-to-hilt/
- 우아한형제들, Dagger 적용기: https://techblog.woowahan.com/2639/

## 버린 대안
- iOS DI 라이브러리(Swinject, Factory): 그래프가 작아 이득이 적다.
- Android Koin: 실행 중에 의존을 찾아 오류가 늦게 드러난다.
- Ktor Client: KMP를 하지 않아 이점이 없다(ADR-0001).
