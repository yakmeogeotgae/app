#!/usr/bin/env python3
"""scripts/lint_ui.py의 '목 API', '화면의 문자열 조합', '화면의 Task', '프리뷰', '마스코트', '내보낸 컴포넌트' 검사 사례. 사용: python3 scripts/test_lint_ui.py"""
import tempfile
import unittest
from pathlib import Path

from lint_ui import check

IOS_APP = "ios/App/Flow/Dependencies.swift"
ANDROID_MAIN = "android/app/src/main/java/app/AppModule.kt"


SCREEN = "ios/App/Features/Family/SampleScreen.swift"
INTERPOLATION = 'Text(String(localized: "title \\(name)"))\n'


class ScreenInterpolationTests(unittest.TestCase):
    def found(self, name, source):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / name
            path.parent.mkdir(parents=True)
            path.write_text(source, encoding="utf-8")
            return [line for line, rule, _ in check(path) if rule == "화면의 문자열 조합"]

    def test_screen_interpolation_fails(self):
        self.assertEqual(self.found(SCREEN, INTERPOLATION), [1])
        self.assertEqual(self.found(SCREEN, 'x\nString(\n    localized: "a \\(Josa.attach(b, .iGa))"\n)\n'), [2])

    def test_interpolation_in_ternary_fails(self):
        source = 'String(\n    localized: isOn ? "a \\(name)"\n        : "b"\n)\n'
        self.assertEqual(self.found(SCREEN, source), [1])

    def test_interpolation_after_nested_parentheses_fails(self):
        self.assertEqual(self.found(SCREEN, 'String(localized: isOn(a) ? "b" : "c \\(d)")\n'), [1])

    def test_key_without_value_passes(self):
        self.assertEqual(self.found(SCREEN, 'String(localized: "title")\nText("\\(a) · \\(b)")\n'), [])
        self.assertEqual(self.found(SCREEN, 'String(localized: "a"), "\\(b)"\n'), [])

    def test_other_files_pass(self):
        for name in ("ios/App/Features/Family/SampleViewModel.swift", "ios/App/Flow/SampleScreen.swift"):
            self.assertEqual(self.found(name, INTERPOLATION), [], name)

    def test_preview_comment_and_allow_pass(self):
        self.assertEqual(self.found(SCREEN, "#Preview {\n    " + INTERPOLATION + "}\n"), [])
        self.assertEqual(self.found(SCREEN, "// " + INTERPOLATION), [])
        self.assertEqual(self.found(SCREEN, "// lint-ui: allow 이유\n" + INTERPOLATION), [])


class MockClientTests(unittest.TestCase):
    def found(self, name, source):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / name
            path.parent.mkdir(parents=True)
            path.write_text(source, encoding="utf-8")
            return [line for line, rule, _ in check(path) if rule == "목 API"]

    def test_ios_app_code_fails(self):
        self.assertEqual(self.found(IOS_APP, "let api = MockApiClient()\n"), [1])
        self.assertEqual(self.found(IOS_APP, "socialLogin: MockSocialLoginClient(),\n"), [1])

    def test_ios_outside_debug_branch_fails(self):
        self.assertEqual(self.found(IOS_APP, "#if DEBUG\n#else\nlet a = MockApiClient()\n#endif\n"), [3])
        self.assertEqual(self.found(IOS_APP, "#if !DEBUG\nlet a = MockApiClient()\n#endif\n"), [2])
        self.assertEqual(self.found(IOS_APP, "#if DEBUG || os(iOS)\nlet a = MockApiClient()\n#endif\n"), [2])
        self.assertEqual(self.found(IOS_APP, "#if DEBUG\n#endif\nlet a = MockApiClient()\n"), [3])
        # `#if !DEBUG #error` 뒤의 코드는 DEBUG 안이 아니다. #error를 지우면 Release에 들어간다.
        self.assertEqual(self.found(IOS_APP, "#if !DEBUG\n#error(\"x\")\n#endif\nMockApiClient()\n"), [4])

    def test_ios_debug_branch_passes(self):
        self.assertEqual(self.found(IOS_APP, "#if DEBUG\nlet a = MockApiClient()\n#endif\n"), [])
        self.assertEqual(self.found(IOS_APP, "#if !DEBUG\n#else\nlet a = MockApiClient()\n#endif\n"), [])
        self.assertEqual(self.found(IOS_APP, "#if DEBUG && os(iOS)\nlet a = MockApiClient()\n#endif\n"), [])
        self.assertEqual(self.found(IOS_APP, "#if DEBUG\n#if os(iOS)\nMockApiClient()\n#endif\n#endif\n"), [])

    def test_preview_comment_and_string_pass(self):
        self.assertEqual(self.found(IOS_APP, "#Preview {\n    Sample(api: MockApiClient())\n}\n"), [])
        self.assertEqual(self.found(ANDROID_MAIN, "@Preview\n@Composable\nfun P() {\n    MockApiClient()\n}\n"), [])
        self.assertEqual(self.found(ANDROID_MAIN, "/**\n * [MockApiClient] 설명\n */\n// MockApiClient\n"), [])
        self.assertEqual(self.found(ANDROID_MAIN, 'val name = "MockApiClient"\n'), [])

    def test_comment_marker_in_string_does_not_hide_code(self):
        source = 'val type = "image/*"\nval api = MockApiClient()\n/* 설명 */\n'
        self.assertEqual(self.found(ANDROID_MAIN, source), [2])

    def test_ios_elseif_branch_fails(self):
        self.assertEqual(self.found(IOS_APP, "#if DEBUG\n#elseif os(iOS)\nMockApiClient()\n#endif\n"), [3])

    def test_tests_and_definitions_pass(self):
        use = "val api = MockApiClient()\n"
        self.assertEqual(self.found("ios/Tests/AppTests/ViewModelTests.swift", use), [])
        self.assertEqual(self.found("ios/YakKit/Sources/YakCore/API/MockApiClient.swift", use), [])
        self.assertEqual(self.found("android/core/data/src/main/java/app/core/data/api/MockApiClient.kt", use), [])
        for source_set in ("test", "testDebug", "androidTest", "debug"):
            self.assertEqual(self.found(f"android/app/src/{source_set}/java/app/Module.kt", use), [], source_set)

    def test_android_release_path_fails(self):
        self.assertEqual(self.found(ANDROID_MAIN, "import app.core.data.api.MockApiClient\n"), [1])
        self.assertEqual(self.found(ANDROID_MAIN, "fun login() = MockSocialLoginClient()\n"), [1])
        self.assertEqual(self.found("android/app/src/release/java/app/Module.kt", "MockApiClient()\n"), [1])

    def test_allow_comment_needs_reason(self):
        self.assertEqual(self.found(ANDROID_MAIN, "MockApiClient() // lint-ui: allow 이유\n"), [])
        self.assertEqual(self.found(ANDROID_MAIN, "MockApiClient() // lint-ui: allow\n"), [1])


class ScreenTaskTests(unittest.TestCase):
    SCREEN = "ios/App/Features/Today/TodayScreen.swift"

    def found(self, name, source):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / name
            path.parent.mkdir(parents=True)
            path.write_text(source, encoding="utf-8")
            return [line for line, rule, _ in check(path) if rule == "화면의 Task"]

    def test_screen_files_fail(self):
        for name in ("Features/A/AScreen.swift", "Features/A/ASheet.swift", "Flow/AStack.swift", "Flow/AViews.swift",
                     "Features/A/ASheets.swift", "AppRootView.swift"):
            self.assertEqual(self.found(f"ios/App/{name}", "Task { await load() }\n"), [1], name)

    def test_task_forms_fail(self):
        for source in ("Task{ load() }", "Task { @MainActor in load() }", "Task(priority: .high) { load() }",
                       "Task.detached { load() }", "Task.init { load() }", "Task<Void, Never> { load() }"):
            self.assertEqual(self.found(self.SCREEN, source + "\n"), [1], source)

    def test_other_task_uses_pass(self):
        source = ("    .task { await load() }\n    .task(id: phase) { await load() }\n"
                  "try await Task.sleep(for: .seconds(1))\nguard !Task.isCancelled else { return }\n"
                  "var saveTask: Task<Void, Never>?\n// Task { }\nlet text = \"Task {\"\n")
        self.assertEqual(self.found(self.SCREEN, source), [])

    def test_debug_and_preview_pass(self):
        self.assertEqual(self.found(self.SCREEN, "#if DEBUG\nTask { load() }\n#endif\n"), [])
        self.assertEqual(self.found(self.SCREEN, "#Preview {\n    Button { Task { load() } }\n}\n"), [])

    def test_reason_comment_passes(self):
        self.assertEqual(self.found(self.SCREEN, "Task { load() } // lint: task-ok 끝까지 보낸다\n"), [])
        self.assertEqual(self.found(self.SCREEN, "// lint: task-ok 끝까지 보낸다\nTask { load() }\n"), [])
        self.assertEqual(self.found(self.SCREEN, "Task { load() } // lint: task-ok\n"), [1])

    def test_non_screen_files_pass(self):
        for name in ("ios/App/Features/A/AViewModel.swift", "ios/Tests/AppTests/AScreen.swift",
                     "ios/YakKit/Sources/YakDesign/AScreen.swift"):
            self.assertEqual(self.found(name, "Task { load() }\n"), [], name)


class PreviewTests(unittest.TestCase):
    PART = "ios/App/Features/A/ACard.swift"
    VIEW = "struct ACard: View {\n    var body: some View { Text(\"a\") }\n}\n"
    LIGHT = "#Preview(\"화이트\") {\n    ACard()\n        .preferredColorScheme(.light)\n}\n"
    DARK = "#Preview(\"다크\") {\n    ACard()\n        .preferredColorScheme(.dark)\n}\n"

    def found(self, name, source):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / name
            path.parent.mkdir(parents=True)
            path.write_text(source, encoding="utf-8")
            return [line for line, rule, _ in check(path) if rule == "프리뷰"]

    def test_view_without_preview_fails(self):
        for name in (self.PART, "ios/App/RootView.swift", "ios/YakKit/Sources/YakDesign/Components/A.swift"):
            self.assertEqual(self.found(name, "import SwiftUI\n\n" + self.VIEW), [3], name)

    def test_view_declaration_forms_fail(self):
        for source in ("private struct A: View {}", "public struct A<Content: View>: View {}",
                       "struct A: Equatable, View {}", "struct A: SwiftUI.View {}"):
            self.assertEqual(self.found(self.PART, source + "\n"), [1], source)

    def test_white_and_dark_preview_passes(self):
        self.assertEqual(self.found(self.PART, self.VIEW + self.LIGHT + self.DARK), [])

    def test_preview_without_dark_fails(self):
        self.assertEqual(self.found(self.PART, self.VIEW + self.LIGHT), [1])
        self.assertEqual(self.found(self.PART, self.VIEW + "let c = Color.dark\n" + self.LIGHT), [1])
        self.assertEqual(self.found(self.PART, self.VIEW + "// " + self.DARK.replace("\n", "\n// ")), [1])

    def test_preview_without_white_fails(self):
        self.assertEqual(self.found(self.PART, self.VIEW + self.DARK), [1])

    def test_non_view_files_pass(self):
        for source in ("struct A: ViewModifier {}", "final class AViewModel {}", "// struct A: View {}",
                       "extension View {}", "struct A: PreviewProvider {}"):
            self.assertEqual(self.found(self.PART, source + "\n"), [], source)

    def test_excluded_paths_pass(self):
        for name in ("ios/App/Flow/AStack.swift", "ios/Tests/AppTests/ACard.swift", "android/app/ACard.swift",
                     "ios/YakKit/Sources/YakDesign/Tokens/AppImage.swift"):
            self.assertEqual(self.found(name, self.VIEW), [], name)

    def test_allow_comment_needs_reason(self):
        self.assertEqual(self.found(self.PART, "// lint-ui: allow 화면 이동만 한다\n" + self.VIEW), [])
        self.assertEqual(self.found(self.PART, "// lint-ui: allow\n" + self.VIEW), [2])


class MascotTests(unittest.TestCase):
    RULES = ("마스코트 그림", "마스코트 크기")

    def found(self, name, source):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / name
            path.parent.mkdir(parents=True)
            path.write_text(source, encoding="utf-8")
            return [(line, rule) for line, rule, _ in check(path) if rule in self.RULES]

    def test_direct_image_use_fails(self):
        cases = {
            "ios/App/Features/A/AScreen.swift": ('Image("mascot_happy")', "Image(.mascotSadSticker)",
                                                 "UIImage(resource: .mascotCheer)"),
            "ios/YakKit/Sources/YakDesign/Components/A.swift": ('Image("mascot_\\(mood.rawValue)")',),
            "android/app/src/main/java/app/A.kt": ("painterResource(R.drawable.mascot_happy)",
                                                   "painterResource(mood.drawable(true))",
                                                   "painterResource(it.drawable(false))", "face.drawable()",
                                                   "MascotMood.Sad.drawable()"),
            "android/app/src/main/res/values/themes.xml": ('<item name="a">@drawable/mascot_happy</item>',),
        }
        for name, sources in cases.items():
            for source in sources:
                self.assertEqual(self.found(name, source + "\n"), [(1, "마스코트 그림")], source)

    def test_component_and_token_files_pass(self):
        for name in ("ios/YakKit/Sources/YakDesign/Components/Mascot.swift",
                     "ios/YakKit/Sources/YakDesign/Tokens/AppImage.swift"):
            self.assertEqual(self.found(name, 'Image("mascot_happy")\n'), [], name)
        for name in ("android/core/designsystem/src/main/java/app/component/Mascot.kt",
                     "android/core/designsystem/src/main/java/app/AppImages.kt"):
            self.assertEqual(self.found(name, "R.drawable.mascot_happy\n"), [], name)

    def test_screen_named_mascot_fails(self):
        self.assertEqual(self.found("ios/App/Features/A/Mascot.swift", 'Image("mascot_happy")\n'),
                         [(1, "마스코트 그림")])

    def test_literal_size_fails(self):
        screen = "ios/App/Features/A/AScreen.swift"
        self.assertEqual(self.found(screen, "Mascot(.happy, size: 100)\n"), [(1, "마스코트 크기")])
        self.assertEqual(self.found(screen, "Mascot(\n    mood(for: a),\n    size: 90\n)\n"), [(1, "마스코트 크기")])
        self.assertEqual(self.found(screen, "Mascot(.happy, size: compact ? 64 : 110)\n"), [(1, "마스코트 크기")])
        self.assertEqual(self.found(screen, "Mascot(.happy, size: Size.mascotError)\n"), [])
        self.assertEqual(self.found(screen, "Mascot(.happy, size: Space.s28, shadow: false).padding(8)\n"), [])

    def test_kotlin_literal_size_fails(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "A.kt"
            path.write_text("Mascot(MascotMood.Happy, size = 100.dp)\n", encoding="utf-8")
            self.assertEqual([rule for _, rule, _ in check(path)], ["직접 쓴 크기"])

    def test_component_use_comment_and_allow_pass(self):
        screen = "ios/App/Features/A/AScreen.swift"
        for source in ("Mascot(.happy, size: Size.mascotEmpty)", "kind == .mascot ? .paw : .mascot",
                       '// Image("mascot_happy")', 'Image("mascot_happy") // lint-ui: allow 이유'):
            self.assertEqual(self.found(screen, source + "\n"), [], source)


class ExportedComponentTests(unittest.TestCase):
    MANIFEST = "android/app/src/main/AndroidManifest.xml"

    def found(self, source, name=MANIFEST):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / name
            path.parent.mkdir(parents=True)
            path.write_text(source, encoding="utf-8")
            return [line for line, rule, _ in check(path) if rule == "내보낸 컴포넌트"]

    def test_unlisted_component_fails(self):
        for tag in ("activity", "activity-alias", "service", "receiver", "provider"):
            source = f'<{tag}\n    android:name=".Other"\n    android:exported="true" />\n'
            self.assertEqual(self.found(source), [3], tag)

    def test_listed_name_with_other_tag_fails(self):
        self.assertEqual(self.found('<receiver android:name=".MainActivity" android:exported="true" />\n'), [1])

    def test_value_other_than_false_fails(self):
        for value in ('"@bool/on"', "'true'", '"TRUE"'):
            self.assertEqual(self.found(f'<service android:exported={value} android:name=".Other" />\n'), [1], value)

    def test_bracket_in_attribute_and_debug_manifest_fail(self):
        source = '<activity android:label="a > b" android:name=".Other" android:exported="true">\n'
        self.assertEqual(self.found(source, "android/app/src/debug/AndroidManifest.xml"), [1])

    def test_allow_comment_does_not_pass(self):
        source = '<!-- lint-ui: allow 이유 -->\n<activity android:name=".Other" android:exported="true" />\n'
        self.assertEqual(self.found(source), [2])

    def test_listed_components_pass(self):
        for tag, name in (("activity", ".MainActivity"), ("service", ".platform.YakMessagingService"),
                          ("activity", ".platform.AppleRedirectActivity"),
                          ("activity", "com.kakao.sdk.auth.AuthCodeHandlerActivity")):
            self.assertEqual(self.found(f'<{tag} android:name="{name}" android:exported="true" />\n'), [], name)

    def test_not_exported_and_comment_pass(self):
        self.assertEqual(self.found('<service android:name=".Other" android:exported="false" />\n'), [])
        self.assertEqual(self.found('<!--\n<activity android:name=".Other" android:exported="true" />\n-->\n'), [])


if __name__ == "__main__":
    unittest.main()
