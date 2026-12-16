#!/usr/bin/env python3
"""lint_vm_tests.py의 테스트. 실행: python3 scripts/test_lint_vm_tests.py"""
import unittest

from lint_vm_tests import check

SWIFT_VIEW_MODEL = """
final class TodayViewModel {
    func give() async {
        do { try await repository.give() } catch {
            switch AppError(error) {
            case .offline, .server: toast = .retry
            case let .conflict(conflict): explain(conflict)
            }
        }
    }
}
"""

KOTLIN_VIEW_MODEL = """
class TodayViewModel {
    fun give() {
        try { repository.give() } catch (error: AppError) {
            when (error) {
                AppError.Offline, AppError.Server -> retry()
                AppError.Forbidden -> leave()
            }
        }
    }
}
"""


def swift_test(*bodies, helper="private func make() -> TodayViewModel { TodayViewModel() }"):
    tests = "\n".join(f'@Test("t{i}") func t{i}() async {{\n{body}\n}}' for i, body in enumerate(bodies))
    return f"struct TodayTests {{\n{helper}\n{tests}\n}}"


def swift(*bodies, view_model=SWIFT_VIEW_MODEL, **options):
    return check({"TodayViewModel.swift": view_model}, [swift_test(*bodies, **options)], swift=True)


def kotlin(*bodies):
    tests = "\n".join(f"@Test\nfun `t{i} (403)`() =\n    runTest {{\n        {body}\n    }}" for i, body in enumerate(bodies))
    source = f"class TodayTest {{\nprivate fun viewModel() = TodayViewModel()\n{tests}\n}}"
    return check({"TodayViewModel.kt": KOTLIN_VIEW_MODEL}, [source], swift=False)


class SwiftTest(unittest.TestCase):
    def test_every_branch_covered(self):
        self.assertEqual(swift("make(); api.fail(ApiError.server)", "make(); api.fail(ApiError.conflict(.stale))"), [])

    def test_missing_branch(self):
        problems = swift("make(); api.fail(ApiError.server)")
        self.assertEqual(len(problems), 1)
        self.assertIn("conflict", problems[0])

    def test_url_error_is_offline(self):
        self.assertEqual(swift("make(); api.fail(URLError(.timedOut))", "make(); // lint-vm: covers AppError.conflict"), [])

    def test_comment_and_string_do_not_count(self):
        problems = swift('make() // ApiError.server\n let a = "ApiError.conflict"')
        self.assertEqual(len(problems), 2)

    def test_other_view_model_test_does_not_count(self):
        problems = swift("make(); api.fail(ApiError.server)", "OtherViewModel(); api.fail(ApiError.conflict(.stale))")
        self.assertIn("conflict", problems[0])

    def test_helper_type_links_view_model(self):
        harness = "}\nstruct Harness { let viewModel = TodayViewModel() }\nstruct More {"
        self.assertEqual(swift("Harness(); api.fail(ApiError.server)", "Harness(); api.fail(ApiError.conflict(.a))",
                               helper=harness), [])

    def test_arguments_count(self):
        source = """struct T {
        @Test("a", arguments: [ApiError.server, ApiError.conflict(.stale)])
        func a(error: ApiError) { TodayViewModel() }
        }"""
        self.assertEqual(check({"TodayViewModel.swift": SWIFT_VIEW_MODEL}, [source], swift=True), [])

    def test_catch_without_switch_needs_failure(self):
        view_model = "final class TodayViewModel { func load() { do {} catch { failed = true } } }"
        self.assertEqual(len(swift("make()", view_model=view_model)), 1)
        self.assertEqual(swift("make(); api.fail(ApiError.server)", view_model=view_model), [])

    def test_comparison_is_a_branch(self):
        view_model = "final class TodayViewModel { func f() { if error == .notFound, id != nil {} } }"
        self.assertIn("notFound", swift("make(); api.fail(ApiError.server)", view_model=view_model)[0])


    def test_default_is_a_branch(self):
        view_model = """final class TodayViewModel { func f() { switch error {
        case .forbidden: leave()
        default: retry()
        } } }"""
        problems = swift("make(); api.fail(ApiError.forbidden)", view_model=view_model)
        self.assertEqual(len(problems), 1)
        self.assertIn("offline", problems[0])


def kotlin_with(view_model, body):
    source = f"class TodayTest {{\n@Test\nfun `t`() {{ TodayViewModel()\n{body}\n}}\n}}"
    return check({"TodayViewModel.kt": view_model}, [source], swift=False)


class KotlinTest(unittest.TestCase):
    def test_every_branch_covered(self):
        self.assertEqual(kotlin("viewModel(); api.fail(IOException())", "viewModel(); api.fail(ApiError.Forbidden)"), [])

    def test_missing_branch(self):
        problems = kotlin("viewModel(); api.fail(ApiError.Server)")
        self.assertEqual(len(problems), 1)
        self.assertIn("forbidden", problems[0])

    def test_if_comparison_and_type_check_are_branches(self):
        view_model = """class TodayViewModel { fun f() {
        if (error == AppError.Offline || error == AppError.Server) retry()
        if (error is AppError.Conflict) explain()
        } }"""
        problems = kotlin_with(view_model, "api.fail(ApiError.Server)")
        self.assertEqual(len(problems), 1)
        self.assertIn("conflict", problems[0])

    def test_arm_split_over_lines_and_else(self):
        view_model = """class TodayViewModel { fun f() { when (error) {
        AppError.NotFound,
        is AppError.Conflict,
        -> reload()
        else -> retry()
        } } }"""
        problems = kotlin_with(view_model, "")
        self.assertEqual(len(problems), 2)
        self.assertEqual(kotlin_with(view_model, "api.fail(ApiError.NotFound); api.fail(IOException())"), [])

    def test_catch_without_branch_needs_failure(self):
        view_model = "class TodayViewModel { fun f() { try { g() } catch (e: AppError) { failed() } } }"
        self.assertEqual(len(kotlin_with(view_model, "")), 1)
        self.assertEqual(kotlin_with(view_model, "api.fail(ApiError.Server)"), [])


if __name__ == "__main__":
    unittest.main()
