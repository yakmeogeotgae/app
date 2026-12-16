#!/usr/bin/env python3
"""뷰모델의 실패 분기마다 테스트가 있는지 본다(docs/guide/flow.md "검사로 올리기").

사용: python3 scripts/lint_vm_tests.py

- 뷰모델(`*ViewModel.swift`, `*ViewModel.kt`)이 오류를 `catch`하면, 그 뷰모델의 테스트 하나는 실패를 넣어야 한다.
- 뷰모델이 `AppError`를 `switch`/`when`/`if`로 나누면, 갈래마다 그 갈래의 오류를 넣는 테스트가 있어야 한다.
  `.offline, .server`처럼 함께 묶은 갈래는 그중 하나면 된다. `default`·`else`는 남은 오류 중 하나면 된다.
- "그 뷰모델의 테스트"는 본문이나 도우미(함수, `Harness` 같은 타입)에 그 뷰모델의 이름이 있는 `@Test`다.
- 오류를 넣는 것으로 보는 글자: `ApiError.x`, `AppError.x`, `URLError(`, `IOException(`.
  목이 스스로 거절하는 테스트(예: 이미 기록한 복용)와 `.notFound`처럼 줄여 쓴 테스트는 본문에 `// lint-vm: covers AppError.conflict`를 적는다.

한계: 뷰모델 단위로 본다. 다음은 잡지 못한다.
- 같은 갈래를 쓰는 동작이 여럿일 때 한 동작의 테스트가 빠진 것. `where`로만 다른 갈래도 같다.
- `AppError`가 아닌 `catch`(`catch .canceled`, `catch (e: Exception)`)와 `try?`, `runCatching`.
- 오류를 넣지 않고 기대값에만 적은 것.
"""
import re
import subprocess
import sys
from pathlib import Path

CASES = ["offline", "server", "conflict", "cooldown", "forbidden", "notFound", "unauthorized"]
# `ApiError`의 이름 → `AppError`의 갈래
API_ERRORS = {
    "server": "server", "badrequest": "server", "conflict": "conflict", "nextleaderrequired": "conflict",
    "nudgecooldown": "cooldown", "forbidden": "forbidden", "familybanned": "forbidden",
    "notfound": "notFound", "unauthorized": "unauthorized",
}
BY_LOWER = {c.lower(): c for c in CASES}

COVERS = re.compile(r"//\s*lint-vm:\s*covers\s+((?:AppError\.\w+[ ,]*)+)")
LEXEME = re.compile(r'"""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])\'|`[^`\n]*`|//[^\n]*|/\*[\s\S]*?\*/')


def strip(source):
    """주석과 문자열을 지운다. 줄 수는 그대로다."""
    source = COVERS.sub(lambda m: m.group(1), source)

    def blank(match):
        text = match.group(0)
        if text.startswith("`"):
            return "_name"
        newlines = "\n" * text.count("\n")
        return newlines if text.startswith("/") else '""' + newlines

    return LEXEME.sub(blank, source)


def closing(text, start):
    """start의 여는 괄호에 맞는 닫는 괄호의 다음 위치."""
    depth = 0
    for i in range(start, len(text)):
        if text[i] in "([{":
            depth += 1
        elif text[i] in ")]}":
            depth -= 1
            if depth == 0:
                return i + 1
    return len(text)


def expression_end(text, start):
    """`fun x() = …`의 본문이 끝나는 위치."""
    i = start
    while i < len(text):
        if text[i] in "([{":
            i = closing(text, i)
            continue
        if text[i] == "}":
            return i
        if text[i] == "\n" and text[start:i].strip() and not text[i:].lstrip().startswith((".", "{", "?:")):
            return i
        i += 1
    return i


def functions(text):
    """(이름, 속한 타입의 범위, 테스트인지, 코드) 목록. 테스트가 없는 타입(`Harness`)은 타입 전체가 도우미 하나다."""
    types = []
    declaration = r"\b(?:struct|class|extension|object|enum)\s+(\w+)[^{\n=]*(?:\([^{]*?\))?[^{\n=]*\{"
    for match in re.finditer(declaration, text):
        types.append((match.end() - 1, closing(text, match.end() - 1), match.group(1), match.start()))
    result = [(name, None, False, text[begin:end]) for start, end, name, begin in types
              if not re.search(r"@(?:Test|ParameterizedTest)\b", text[start:end])]
    previous = 0
    for match in re.finditer(r"\b(?:func|fun)\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+)\s*(?:<[^>(]*>)?\s*\(", text):
        head_end = closing(text, match.end() - 1)
        body = re.compile(r"[{=]").search(text, head_end)
        if not body:
            continue
        brace = body.group(0) == "{"
        end = closing(text, body.start()) if brace else expression_end(text, body.end())
        # 속성(`@Test(arguments:)`)은 앞 함수나 타입의 시작과 이 함수 사이에 있다.
        head = text[previous:match.start()]
        attribute = re.search(r"@(?:Test|ParameterizedTest)\b[\s\S]*$", head)
        outer = [t for t in types if t[0] < match.start() < t[1]]
        scope = min(outer, key=lambda t: t[1] - t[0])[:2] if outer else None
        code = (attribute.group(0) if attribute else "") + text[match.start():end]
        result.append((match.group(1), scope, bool(attribute), code))
        previous = end
    return result


def injected(code):
    found = set()
    for kind, name in re.findall(r"\b(ApiError|AppError)\.(\w+)", code):
        table = API_ERRORS if kind == "ApiError" else BY_LOWER
        if name.lower() in table:
            found.add(table[name.lower()])
    if re.search(r"\b(URLError|IOException)\s*\(", code):
        found.add("offline")
    return found


def test_cases(sources):
    """테스트마다 (도우미까지 펼친 코드)."""
    cases = []
    for source in sources:
        all_functions = functions(strip(source))
        helpers = [f for f in all_functions if not f[2]]
        for name, scope, is_test, code in all_functions:
            if not is_test:
                continue
            expanded, seen, pending = [code], set(), [code]
            while pending:
                current = pending.pop()
                for called in set(re.findall(r"(?<![\w.])(\w+)\s*[({]", current)):
                    if called in seen:
                        continue
                    seen.add(called)
                    near = [h for h in helpers if h[0] == called and h[1] == scope]
                    for helper in near or [h for h in helpers if h[0] == called and h[1] is None]:
                        expanded.append(helper[3])
                        pending.append(helper[3])
            cases.append("\n".join(expanded))
    return cases


def names_in(pattern):
    return frozenset(BY_LOWER[n.lower()] for n in re.findall(r"\.(\w+)", pattern) if n.lower() in BY_LOWER)


def rest_of(arms):
    """`default`·`else`가 받는 오류. AppError를 나누는 갈래가 없으면 빈 집합이다."""
    named = frozenset().union(*arms) if arms else frozenset()
    return frozenset(CASES) - named if named else frozenset()


def swift_branches(text):
    branches = set()
    for match in re.finditer(r"\bswitch\s+(?:AppError\([^)]*\)|(?:\w*[eE]rror|failure))\s*\{", text):
        body = text[match.end() - 1:closing(text, match.end() - 1)]
        arms = []
        for case in re.finditer(r"\bcase\s+((?:let\s+)?\.[\s\S]*?):(?=\s)", body):
            # 연관 값과 `where` 조건의 이름은 갈래의 이름이 아니다.
            pattern = re.sub(r"\([^()]*\)|\bwhere\b[\s\S]*", "", case.group(1))
            arms.append(names_in(pattern))
        branches.update(arms)
        if re.search(r"\bdefault\s*:", body):
            branches.add(rest_of(arms))
    for line in text.splitlines():
        if re.search(r"\b(if|guard|where)\b", line):
            compared = re.findall(r"\b\w*[eE]rror\s*(?:==|!=)\s*(?:AppError)?(\.\w+)|\bcase\s+(\.\w+)[^=]*=\s*\w*[eE]rror\b",
                                  line)
            branches.add(names_in(" ".join(a or b for a, b in compared)))
    return branches - {frozenset()}


def kotlin_branches(text):
    arm = r"((?:(?:is\s+)?AppError\.\w+\s*,\s*)*(?:is\s+)?AppError\.\w+)\s*,?\s*->"
    branches = {names_in(found) for found in re.findall(arm, text)}
    for match in re.finditer(r"\bwhen\s*(?=[({])", text):
        brace = match.end()
        if text[brace] == "(":
            brace = text.find("{", closing(text, brace))
        body = text[brace:closing(text, brace)]
        if re.search(r"\belse\s*->", body):
            branches.add(rest_of([names_in(found) for found in re.findall(arm, body)]))
    for line in text.splitlines():
        if re.search(r"\bif\s*\(", line):
            compared = re.findall(r"(?:==|!=|\bis)\s+AppError(\.\w+)", line)
            branches.add(names_in(" ".join(compared)))
    return branches - {frozenset()}


def catches(text, swift):
    if swift:
        return bool(re.search(r"\bcatch\s*(\{|let\b)", text))
    return bool(re.search(r"\bcatch\s*\(\s*\w+\s*:\s*AppError\b", text))


def check(view_models, tests, swift):
    """view_models: {경로: 코드}, tests: [코드]. 문제 목록을 돌려준다."""
    cases = test_cases(tests)
    problems = []
    for path, source in sorted(view_models.items()):
        name = Path(path).stem
        text = strip(source)
        covered = set()
        for case in cases:
            if re.search(rf"\b{name}\b", case):
                covered |= injected(case)
        branches = (swift_branches if swift else kotlin_branches)(text)
        missing = sorted(sorted(b, key=CASES.index) for b in branches if not b & covered)
        for branch in missing:
            problems.append(f"{path}: {', '.join(branch)} 갈래를 확인하는 {name} 테스트가 없습니다")
        if not covered and not missing and catches(text, swift):
            problems.append(f"{path}: 오류를 잡지만 {name}의 테스트에 실패를 넣는 것이 없습니다")
    return problems


def main():
    root = Path(subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True, text=True,
                               check=True).stdout.strip())
    files = subprocess.run(["git", "ls-files", "--cached", "--others", "--exclude-standard", "ios", "android"],
                           cwd=root, capture_output=True, text=True, check=True).stdout.split("\n")
    files = [f for f in files if f and (root / f).is_file()]

    def read(f):
        return (root / f).read_text(encoding="utf-8")

    problems = []
    for swift, suffix, is_test in (
        (True, ".swift", lambda f: f.startswith("ios/Tests/")),
        (False, ".kt", lambda f: "/src/test/" in f),
    ):
        sources = [f for f in files if f.endswith(suffix)]
        view_models = {f: read(f) for f in sources
                       if f.endswith("ViewModel" + suffix) and not is_test(f)}
        problems += check(view_models, [read(f) for f in sources if is_test(f)], swift)

    for problem in problems:
        print(problem)
    if problems:
        print(f"\n{len(problems)}건. 그 오류를 넣는 뷰모델 테스트를 더하세요.")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
