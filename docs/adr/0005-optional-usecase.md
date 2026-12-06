# ADR-0005: UseCase는 규칙이 복잡할 때만 두고, 보통은 뷰모델이 Repository를 부른다

- 상태: 승인

## 상황
클린 아키텍처의 Domain 계층(UseCase)을 모든 기능에 둘지 정해야 한다.

## 결정
- 기본 흐름은 View → ViewModel → Repository → ApiClient다.
- 여러 Repository를 묶거나, 한 규칙을 두 화면 이상이 쓰거나, 위젯·워치가 화면 밖에서 부를 동작(예: 먹였어요 기록)만 UseCase로 둔다.
- 시간 판정과 조사 처리는 UseCase가 아니라 `TimeRules`, `Josa`의 순수 함수다.

## 이유
- 카카오페이는 Domain의 강제성을 낮춰, 복잡한 로직이 있을 때만 UseCase를 두고 단순 요청은 ViewModel이 Repository를 바로 부르게 했다.
- 배민 Android는 계층을 나눠 재사용의 이점을 얻었지만, 클래스 파일 수가 늘고 Repository → RepositoryImpl → DataSource → DataSourceImpl의 흐름을 처음 보는 사람이 따라가기 어렵다고 적었다.
- 위젯에서 바로 기록하려면 기록 동작이 뷰모델 밖에 있어야 한다(`docs/04-native-spec.md` 11절).

## 근거 자료
- 카카오페이, 사장님플러스 앱 아키텍처 전환 이후에 대하여: https://tech.kakaopay.com/post/ifkakao2024-architecture-migration-for-ceo-app/
- 우아한형제들, 클린 아키텍처와 함께하는 배민앱: https://techblog.woowahan.com/2602/

## 버린 대안
- 모든 기능에 UseCase: 단순 전달 클래스가 화면 수만큼 늘어난다.
- Repository 없이 뷰모델이 ApiClient를 부르기: 오류 변환과 모델 변환이 화면마다 흩어진다.
