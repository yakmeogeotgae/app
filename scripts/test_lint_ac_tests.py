#!/usr/bin/env python3
"""lint_ac_tests.py의 테스트. 실행: python3 scripts/test_lint_ac_tests.py"""
import unittest

from lint_ac_tests import check, ticket_of

IOS = "ios/Tests/YakmeogeotgaeTests/TodayTests.swift"
IOS_UI = "ios/Tests/YakmeogeotgaeUITests/TodayUITests.swift"
KOTLIN = "android/app/src/test/java/app/TodayTest.kt"
FLOW = "android/app/src/testDebug/java/app/flow/TodayFlowTest.kt"


def spec(*rows):
    table = "".join(f"| {number} | {situation} | 결과 | 근거 |\n" for number, situation in rows)
    return f"# Spec\n\n## 수용 기준\n| 번호 | 상황 | 결과 | 근거 |\n|---|---|---|---|\n{table}\n## AI가 정한 것\n"


def swift(*names):
    return "".join(f'@Test("{name}")\nfunc t{i}() {{}}\n' for i, name in enumerate(names))


def kotlin(*names):
    return "".join(f"@Test\nfun `{name}`() {{}}\n" for name in names)


class AcTests(unittest.TestCase):
    def run_check(self, rows, tests, specs=None, ticket=7, name="7-ios-today.md"):
        return check(ticket, {name: spec(*rows), **(specs or {})}, tests)

    def missing(self, *args, **kwargs):
        return [p.split(":")[1].strip().split()[0] for p in self.run_check(*args, **kwargs)]

    def test_every_criterion_needs_a_test(self):
        rows = [("AC-1", "기록한다"), ("AC-2", "건너뛴다")]
        self.assertEqual(self.missing(rows, {IOS: swift("기록 [#7 AC-1]")}), ["AC-2"])
        self.assertEqual(self.run_check(rows, {IOS: swift("기록 [#7 AC-1]", "건너뜀 [#7 AC-2, DOSE-3]")}), [])
        self.assertEqual(self.run_check(rows, {KOTLIN: kotlin("기록 (#7 AC-1)", "건너뜀 #7 AC-2")}), [])

    def test_lists_and_ranges_in_a_tag(self):
        rows = [(f"AC-{n}", "기록한다") for n in (1, 2, 3, 4, 5)]
        self.assertEqual(self.run_check(rows, {IOS: swift("a [#7 AC-1·2, AC-3]", "b [#7 AC-4~AC-5]")}), [])
        self.assertEqual(self.run_check(rows, {IOS: swift("a [#7 AC-1~5]")}), [])

    def test_other_tickets_and_other_numbers_do_not_count(self):
        rows = [("AC-5", "기록한다")]
        for name in ("a [#8 AC-5]", "a [#7 AC-50]", "a [#70 AC-5]", "a [#7 AC-1, 백엔드 spec 65 AC-5]",
                     "a [#7 AC-1, DOSE-5]", "a [#7 AC-1, #8 AC-5]"):
            with self.subTest(name):
                self.assertEqual(self.missing(rows, {IOS: swift(name)}), ["AC-5"])

    def test_multiline_test_annotation_counts(self):
        code = '@Test(\n    "경계 [#7 AC-1]",\n    arguments: [1, 2]\n)\nfunc t(n: Int) {}\n'
        self.assertEqual(self.run_check([("AC-1", "기록한다")], {IOS: code}), [])

    def test_comments_and_app_code_do_not_count(self):
        rows = [("AC-1", "기록한다")]
        comment = "/** 흐름 [#7 AC-1] */\nclass T\n// @Test(\"x [#7 AC-1]\")\n"
        self.assertEqual(self.missing(rows, {IOS: comment, FLOW: comment}), ["AC-1"])
        app = "ios/App/Today.swift"
        self.assertEqual(self.missing(rows, {app: swift("a [#7 AC-1]")}), ["AC-1"])

    def test_package_tests_count_and_row_numbers_may_carry_the_platform(self):
        rows = [("AC-1 (Android)", "기록한다"), ("AC-2", "건너뛴다")]
        tests = {"ios/YakKit/Tests/YakCoreTests/RulesTests.swift": swift("a [#7 AC-2]"),
                 "android/core/domain/src/test/java/RulesTest.kt": kotlin("b (#7 AC-1)")}
        self.assertEqual(self.run_check(rows, tests), [])

    def test_screen_and_document_criteria_are_skipped(self):
        rows = [("AC-1", "[화면] 화면을 본다"), ("AC-2", "[문서] 문서를 본다")]
        self.assertEqual(self.run_check(rows, {}), [])

    def test_platform_marker_needs_that_platform(self):
        rows = [("AC-1", "[Android] 돌아온 값이 다르다")]
        self.assertEqual(self.missing(rows, {IOS: swift("a [#7 AC-1]")}), ["AC-1"])
        self.assertEqual(self.run_check(rows, {KOTLIN: kotlin("a (#7 AC-1)")}), [])

    def test_navigation_criterion_needs_a_flow_test(self):
        for situation in ("시스템 뒤로 가기를 누른다", "저장하면 가족 탭으로 돌아온다", "설정 화면으로 간다"):
            with self.subTest(situation):
                problems = self.run_check([("AC-1", situation)], {KOTLIN: kotlin("a (#7 AC-1)")})
                self.assertEqual(len(problems), 1)
                self.assertIn("흐름 테스트", problems[0])
                self.assertEqual(self.run_check([("AC-1", situation)], {FLOW: kotlin("a (#7 AC-1)")}), [])

    def test_ios_flow_tests_tag_in_comments_or_messages(self):
        rows = [("AC-1", "뒤로 간다")]
        self.assertEqual(self.run_check(rows, {IOS_UI: "/// 뒤로 가기 [#7 AC-1]\nfunc testBack() {}\n"}), [])
        self.assertEqual(self.run_check(rows, {IOS_UI: 'XCTAssertTrue(ok, "[#7 AC-1]")\n'}), [])

    def test_state_rollback_is_not_navigation_and_unit_marker_opts_out(self):
        rows = [("AC-1", "실패하면 줄이 누르기 전으로 돌아가고 토스트가 보인다"), ("AC-2", "[단위] 뒤로 간다")]
        self.assertEqual(self.run_check(rows, {IOS: swift("a [#7 AC-1, AC-2]")}), [])

    def test_android_ticket_may_use_the_ios_pair_number(self):
        ios = {"5-ios-today.md": spec(("AC-1", "기록한다"), ("AC-2", "[화면] 본다"), ("AC-3", "뒤로 간다"))}
        rows = [("AC-1~AC-3", "#5의 AC-1~AC-3의 상황")]
        android = dict(specs=ios, name="7-android-today.md")
        flow = {KOTLIN: kotlin("a (#5 AC-1)"), FLOW: kotlin("b (#5 AC-3)")}
        self.assertEqual(self.run_check(rows, flow, **android), [])
        self.assertEqual(self.missing(rows, {KOTLIN: kotlin("a (#5 AC-1, AC-3)")}, **android), ["AC-3"])
        # iOS 테스트는 Android 티켓의 기준을 채우지 않는다.
        self.assertEqual(self.missing(rows, {IOS: swift("a [#5 AC-1, AC-3]")}, **android), ["AC-1", "AC-3"])

    def test_pair_is_read_from_the_related_line(self):
        text = spec(("AC-1", "기록한다")).replace("# Spec\n", "# Spec\n- 관련: `docs/spec/5-ios-today.md`(iOS 짝)\n")
        self.assertEqual(check(7, {"7-android-today.md": text}, {KOTLIN: kotlin("a (#5 AC-1)")}), [])

    def test_ticket_without_a_spec_passes(self):
        self.assertEqual(check(9, {"7-ios-today.md": spec(("AC-1", "기록한다"))}, {}), [])

    def test_spec_without_a_criteria_table_fails(self):
        self.assertEqual(len(check(7, {"7-ios-today.md": "# Spec\n"}, {})), 1)

    def test_ticket_number_comes_from_the_branch(self):
        self.assertEqual(ticket_of("ci/60-ac-test-check"), 60)
        self.assertIsNone(ticket_of("main"))
        self.assertIsNone(ticket_of("HEAD"))


if __name__ == "__main__":
    unittest.main()
