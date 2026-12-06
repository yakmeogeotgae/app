# ADR-0007: iOS 프로젝트 파일은 XcodeGen으로 만든다

- 상태: 승인

## 상황
`.xcodeproj`(pbxproj)는 사람도 AI도 고치기 어렵고 충돌이 잦다. 프로젝트를 설정 파일에서 만드는 도구를 정해야 한다.

## 결정
`ios/project.yml`만 고치고 `xcodegen generate`로 프로젝트를 만든다. `.xcodeproj`는 Git에 올리지 않는다.

## 이유
- 명세가 XcodeGen을 정했다(`docs/04-native-spec.md` 2절). YAML 하나라 AI가 고치기 쉽고 diff가 읽힌다.
- 타깃이 앱 하나와 로컬 패키지 하나라, 모듈 생성 템플릿이나 의존 그래프 도구가 필요 없다.

## 근거 자료
- 토스는 모듈 약 700개를 Tuist의 템플릿과 Scaffold로 "단 1줄의 코드로" 만든다: https://toss.tech/article/slash23-iOS

## 버린 대안
- Tuist: Swift로 프로젝트를 정의하고 모듈 템플릿, 캐시를 준다. 모듈이 많을 때 이점이 크지만, 이 앱은 모듈이 적고 Tuist의 버전 관리와 학습 비용이 더 든다.
- `.xcodeproj` 직접 관리: 충돌과 AI의 편집 오류가 잦다.

## 다시 볼 때
- ADR-0006의 기능 모듈 나눔을 시작할 때 (Tuist로 옮기기 검토)
