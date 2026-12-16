#!/usr/bin/env python3
"""lint_limit_tests.py의 테스트. 실행: python3 scripts/test_lint_limit_tests.py"""
import unittest

from lint_limit_tests import check

SWIFT = """
public enum NicknameRules {
    public static let maxLength = 30
}
"""

KOTLIN = """
object PrescriptionRules {
    const val AMOUNT_MAX = 999.9
}
"""


def swift_test(body, attribute="@Test"):
    return f'struct NicknameRulesTests {{\n    {attribute} func limit() {{\n        {body}\n    }}\n}}\n'


class LimitTests(unittest.TestCase):
    def missing(self, source, test):
        return check({"Rules.swift": source}, [test])

    def test_three_points_pass(self):
        body = "for n in [29, 30, 31] { NicknameRules.validate(n) }"
        self.assertEqual(self.missing(SWIFT, swift_test(body)), [])

    def test_missing_point_is_reported(self):
        body = 'NicknameRules.validate(String(repeating: "가", count: 30)); NicknameRules.validate(31)'
        problems = self.missing(SWIFT, swift_test(body))
        self.assertEqual(len(problems), 1)
        self.assertIn("NicknameRules.maxLength = 30의 경계 테스트에 29이(가)", problems[0])

    def test_ranges_arguments_and_constant_expressions_count(self):
        for test in (
            swift_test("NicknameRules.validate(n)", "@Test(arguments: 29...31)"),
            swift_test("NicknameRules.validate(NicknameRules.maxLength - 1)\n"
                       "NicknameRules.validate(NicknameRules.maxLength)\n"
                       "NicknameRules.validate(NicknameRules.maxLength + 1)"),
        ):
            self.assertEqual(self.missing(SWIFT, test), [])

    def test_numbers_of_other_types_do_not_count(self):
        test = swift_test("FamilyRules.validate([29, 30, 31])")
        self.assertIn("29, 30, 31", self.missing(SWIFT, test)[0])

    def test_tests_of_a_file_using_the_type_count(self):
        sources = {"NicknameRules.swift": SWIFT, "a/ProfileViewModel.swift": "let x = NicknameRules.validate(name)"}
        test = swift_test("ProfileViewModel().fill([29, 30, 31])")
        self.assertEqual(check(sources, [test]), [])

    def test_waiting_loops_and_excluded_range_end_do_not_count(self):
        source = "enum NicknameRules {\n    static let maxSlots = 10\n}"
        for body in ("for _ in 0 ..< 50 { await Task.yield() }", "repeat(50) { yield() }", "check(0 ..< 9)"):
            problems = self.missing(source, swift_test(f"NicknameRules.validate(9); {body}"))
            self.assertIn("10, 11", problems[0], body)

    def test_decimal_limit_uses_last_digit_and_numeric_strings(self):
        test = ('class T {\n  @Test\n  fun limit() {\n'
                '    PrescriptionRules.amount("999.8"); PrescriptionRules.amount("999.9")\n'
                '    PrescriptionRules.amount("1000")\n  }\n}\n')
        self.assertEqual(self.missing(KOTLIN, test), [])

    def test_private_word_part_and_allowed_constants_are_skipped(self):
        source = """
        enum A {
            private static let maxTries = 5
            static let minutes = 60
            // lint-limit: allow 화면 배치 값
            static let minRows = 3
        }
        """
        self.assertEqual(self.missing(source, ""), [])

    def test_allow_without_reason_is_reported(self):
        source = "enum A {\n    static let minRows = 3 // lint-limit: allow\n}"
        self.assertEqual(len(self.missing(source, "")), 1)

    def test_long_literals_and_enum_class(self):
        source = "enum class Retry {\n    ;\n    companion object {\n        const val MAX = 5L\n    }\n}"
        test = "class T {\n  @Test\n  fun limit() { Retry.check(4L, 5L, 6L) }\n}"
        self.assertEqual(self.missing(source, test), [])
        other = "class T {\n  @Test\n  fun limit() { class Other; check(4, 5, 6) }\n}"
        self.assertIn("Retry.MAX", self.missing(source, other)[0])

    def test_top_level_constant_belongs_to_file(self):
        problems = check({"a/TodayViewModel.kt": "const val SKIP_REASON_LIMIT = 200\n"}, [])
        self.assertIn("TodayViewModel.SKIP_REASON_LIMIT", problems[0])


if __name__ == "__main__":
    unittest.main()
