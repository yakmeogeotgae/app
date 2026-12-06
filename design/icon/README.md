# 앱 아이콘 (귀 달린 알약, 코랄 #FF6B57)

- app-icon-ios-1024.png: iOS용 1024x1024, 투명도 없음, 모서리는 둥글게 자르지 않음 (iOS가 자동으로 깎음)
- android-adaptive-foreground-1024.png / android-adaptive-background-1024.png: Android 적응형 아이콘. 마스코트는 안전 영역(가운데 약 61%) 안에 있음
- play-store-512.png: Google Play 등록용 512x512
- preview.png: 모서리를 깎아 본 미리보기 (확인용, 앱에 넣지 않음)

## iOS에 넣는 법 (Xcode)
1. Assets.xcassets › AppIcon을 고르고, 오른쪽 속성에서 iOS를 Single Size로 둬요.
2. app-icon-ios-1024.png를 1024 칸에 끌어다 놓아요. 다크·틴트 칸은 비워 둬요(시스템이 만들어 줘요).
3. App Store Connect에도 같은 파일을 써요.

## Android에 넣는 법 (Android Studio)
1. app 모듈에서 New › Image Asset › Launcher Icons (Adaptive and Legacy)를 열어요.
2. Foreground Layer: Image로 android-adaptive-foreground-1024.png, Trim은 No, Resize는 100%.
3. Background Layer: Image로 android-adaptive-background-1024.png.
4. Legacy·Round 아이콘도 함께 만들게 두고 Finish. Google Play Console에는 play-store-512.png를 올려요.

(옛 Flutter 방법은 `_archive/flutter/icon-README.md`에 있어요.)

참고: Android 13의 테마 아이콘(단색)은 아직 만들지 않았음.
