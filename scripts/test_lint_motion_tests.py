#!/usr/bin/env python3
"""lint_motion_tests.py의 테스트. 실행: python3 scripts/test_lint_motion_tests.py"""
import unittest

from lint_motion_tests import check

KOTLIN = """
import androidx.compose.animation.core.rememberInfiniteTransition

@Composable
fun SkeletonList() {
    val alpha = rememberInfiniteTransition().animateFloat()
}
"""

SWIFT = """
struct SkeletonList: View {
    var body: some View {
        content.phaseAnimator([1, 0.5]) { view, opacity in view }
    }
}
"""


def kotlin_test(body, helper=""):
    return f"class T {{\n    {helper}\n    @Test\n    fun still() {{\n        {body}\n    }}\n}}\n"


def swift_test(body, helper=""):
    return f"struct T {{\n    {helper}\n    @Test func still() {{\n        {body}\n    }}\n}}\n"


class MotionTests(unittest.TestCase):
    def kotlin(self, test, source=KOTLIN):
        return check({"a/Skeleton.kt": source}, {".kt": [test]})

    def swift(self, test, source=SWIFT):
        return check({"a/Skeleton.swift": source}, {".swift": [test]})

    def test_component_test_with_reduce_motion_passes(self):
        self.assertEqual(self.kotlin(kotlin_test("setReduceMotion(true); setContent { SkeletonList() }")), [])
        scale = "Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)"
        self.assertEqual(self.kotlin(kotlin_test(f"{scale}; SkeletonList()")), [])
        body = "render(SkeletonList().environment(\\._accessibilityReduceMotion, true))"
        self.assertEqual(self.swift(swift_test(body)), [])

    def test_helpers_count(self):
        helper = "private fun show() { compose.setContent { SkeletonList() } }"
        self.assertEqual(self.kotlin(kotlin_test("setReduceMotion(true); show()", helper)), [])
        helper = ("private func shot(reduceMotion: Bool) {\n"
                  "    render(SkeletonList().environment(\\._accessibilityReduceMotion, reduceMotion))\n    }")
        self.assertEqual(self.swift(swift_test("shot(reduceMotion: true)", helper)), [])
        self.assertEqual(len(self.swift(swift_test("shot(reduceMotion: false)", helper))), 1)

    def test_missing_or_motion_on_test_is_reported(self):
        for body in ("setReduceMotion(false); SkeletonList()", "setReduceMotion(true); OtherList()",
                     "Rule.moves(reduceMotion = true); SkeletonList()"):
            problems = self.kotlin(kotlin_test(body))
            self.assertEqual(len(problems), 1, body)
            self.assertIn("a/Skeleton.kt:6:", problems[0])
        self.assertIn("a/Skeleton.swift:4:", self.swift(swift_test("SkeletonList()"))[0])

    def test_imports_comments_and_allowed_lines_are_skipped(self):
        source = ("import a.animateItem\n// rememberInfiniteTransition()\n"
                  "// lint-motion: allow 진행 막대\nfun Bar() { bar.animateTo(0f) }\n")
        self.assertEqual(self.kotlin("", source), [])

    def test_allow_without_reason_is_reported(self):
        self.assertEqual(len(self.kotlin("", "fun Bar() { bar.animateTo(0f) } // lint-motion: allow")), 1)

    def test_known_gaps_are_skipped_until_fixed(self):
        sources = {"a/Skeleton.kt": KOTLIN}
        self.assertEqual(check(sources, {}, {"a/Skeleton.kt"}), [])
        fixed = {".kt": [kotlin_test("setReduceMotion(true); SkeletonList()")]}
        self.assertIn("KNOWN에서 지우세요", check(sources, fixed, {"a/Skeleton.kt"})[0])
        self.assertIn("KNOWN에서 지우세요", check({}, {}, {"a/Gone.kt"})[0])


if __name__ == "__main__":
    unittest.main()
