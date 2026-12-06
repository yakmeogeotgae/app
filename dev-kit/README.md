# 약먹었개 dev-kit (2026-12-06, 네이티브)

디자인 v1.1을 iOS(SwiftUI)와 Android(Compose) 코드로 바로 옮길 수 있게 만든 재료예요. 손으로 다시 옮겨 적지 말고 그대로 복사해서 써요.

## 들어 있는 것

| 폴더 | 내용 | 어디로 |
|---|---|---|
| `ios/DesignSystem/` | `AppColor`(화이트·다크 자동), `AppFont`(Pretendard, Dynamic Type, 고정폭 숫자), `AppLayout`(간격·모서리·크기·그림자), `Motion`(길이·곡선·스프링·누름·흔들림), `Haptic`(5종), `AppImage`(그림 이름, `Mascot` 뷰) | `ios/YakKit/Sources/YakDesign/Tokens/` |
| `ios/Assets.xcassets` | 그림 63개. 벡터 유지, 아이콘은 template(색 입힘), 마스코트·아바타·발도장은 원래 색 | `ios/App/Resources/` |
| `android/designsystem/` | `AppColors`, `AppType`, `Dimens`(Space·Radius·AppShapes·Sizes·Strokes·그림자), `Motion`, `Haptics`, `YakTheme`, `AppImages` | `android/core/designsystem/src/main/java/app/yakmeogeotgae/core/designsystem/` |
| `android/res/drawable/` | 같은 그림 63개를 VectorDrawable XML로. 아이콘은 검은 선이라 `tint`로 색 입힘 | `android/core/designsystem/src/main/res/drawable/` |
| `fonts/` | Pretendard 500·600·700·800 OTF와 라이선스(SIL OFL, 앱에 넣어도 돼요) | iOS `App/Resources/Fonts/`, Android `res/font/`(소문자 이름) |
| `shared/time-rules-cases.json` | 시간 규칙 경계값 사례. 두 앱 테스트가 같은 파일을 읽어요 | 저장소 `shared/` |
| `assets/` | 원본 SVG와 미리보기 `_preview.png` | 참고용 |

- 그림 이름은 두 플랫폼이 같아요: `ic_bell`, `mascot_happy`, `mascot_happy_sticker`, `pet_dog1`, `member_sun`, `effect_paw`.
- Android 벡터는 원본 SVG와 하나씩 겹쳐 그려 보고 같은 모양인지 확인했어요. 반려동물 아바타는 원으로 잘려 있어요.
- 토큰 코드는 여기서 컴파일해 보지 못했어요. 1단계에서 Claude Code가 빌드하면서 자잘한 오류(import, 패키지 이름)를 고칠 거예요. 값은 DESIGN.md와 같아요.
- Android 패키지는 예시로 `app.yakmeogeotgae`를 썼어요. 바꾸면 `package` 줄만 고치면 돼요.

## Claude Code로 개발하는 순서

1. **저장소 만들기**: 묶음을 푼 폴더에서 `bash starter/setup.sh ~/dev/yakmeogeotgae-app`. 저장소 하나에 `ios/`, `android/`, `design/`, `docs/`, `shared/`, `dev-kit/`, CLAUDE.md 3개가 생겨요.
2. **Claude Code 열기**: 저장소 맨 위에서 `claude`. 맨 위 CLAUDE.md(공통)와 `ios/CLAUDE.md`, `android/CLAUDE.md`(플랫폼별)를 알아서 읽어요.
3. **프롬프트 붙여 넣기**: `docs/05-prompts.md`의 1-iOS → 1-Android → 2-iOS → … 순서. 한 단계씩 확인하고 커밋해요.
4. **눈으로 맞추기**: 단계마다 Claude Code가 시뮬레이터·에뮬레이터 스크린샷을 찍어 `design/screens/`의 같은 ID PNG와 비교해요. 다른 곳이 있으면 "표로 알려주고 맞춰줘".
5. **두 앱 맞추기**: Android 단계는 "iOS에서 만든 걸 옮겨줘"로 시작해요. 이름이 같아서 Claude Code가 짝을 찾기 쉬워요.

## 왜 이렇게 나눴나

- **저장소 하나(모노레포)**: 디자인 문서와 시간 규칙 사례를 한 벌만 두고, Claude Code가 iOS 코드를 옆에 두고 Android로 옮길 수 있어요.
- **UI 없는 핵심 모듈**(iOS `YakCore`, Android `core:domain`·`core:data`): 나중에 위젯, Apple Watch, 갤럭시 워치(Wear OS)가 이 모듈을 그대로 가져다 써요. 자세한 건 `docs/04-native-spec.md` 11절.
- **XcodeGen**: Xcode 프로젝트 파일(.pbxproj)은 사람도 AI도 고치기 어려워요. `project.yml`만 고치면 돼요.
