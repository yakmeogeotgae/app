#!/usr/bin/env python3
"""scripts/lint_ui.py의 '목 API' 검사 사례. 사용: python3 scripts/test_lint_ui.py"""
import tempfile
import unittest
from pathlib import Path

from lint_ui import check

IOS_APP = "ios/App/Flow/Dependencies.swift"
ANDROID_MAIN = "android/app/src/main/java/app/AppModule.kt"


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


if __name__ == "__main__":
    unittest.main()
