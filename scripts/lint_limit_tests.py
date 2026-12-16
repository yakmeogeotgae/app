#!/usr/bin/env python3
"""한도 상수마다 경계 테스트 세 점(직전, 정확히, 직후)이 있는지 본다(docs/guide/flow.md "검사로 올리기").

사용: python3 scripts/lint_limit_tests.py

- 한도 상수는 이름에 max·min·limit이 있고 값이 숫자인 앱 코드의 상수다(예: `NicknameRules.maxLength = 30`).
- 그 상수의 테스트에 값-1, 값, 값+1이 모두 있어야 한다. 그 상수의 테스트는 본문이나 도우미에 타입(파일 맨 위의 상수는
  파일) 이름이나 그 타입을 쓰는 파일의 이름(예: `PrescriptionFormViewModel`)이 있는 `@Test`다.
  숫자(`31`), 범위(`29...31`, `29..31`, 끝값을 뺀 `29..<32`), 상수 식(`maxLength + 1`)을 센다. 반복 횟수(`for _ in`, `repeat(50)`)는 세지 않는다. 값이 소수이면 간격은 소수의 마지막 자리다.
- 비공개 상수, 목(`Mock*`), 디자인 시스템 모듈은 보지 않는다.
- 꼭 필요하면 상수의 줄이나 바로 윗줄에 `lint-limit: allow <이유>`를 적는다.

한계: 다음은 잡지 못한다. 리뷰어가 본다.
- 상수가 아닌 경계(날짜의 `today`, 글자로 적은 `count >= 3`, 시각).
- 숫자가 테스트에 있지만 그 상수의 입력이 아닌 것.
"""
import re
import subprocess
import sys
from decimal import Decimal
from pathlib import Path

from lint_vm_tests import closing, strip, test_cases

ALLOW = re.compile(r"lint-limit:\s*allow\s+\S")
CONSTANT = re.compile(r"^[ \t]*((?:[\w@]+[ \t]+)*)(?:let|val)[ \t]+(\w+)[ \t]*(?::[ \t]*\w+[ \t]*)?="
                      r"[ \t]*(\d[\d_]*(?:\.\d+)?)L?[ \t]*(?://.*)?$", re.M)
# `maxLength`, `AMOUNT_MAX`, `skipReasonLimit`. `minutes`처럼 낱말의 일부인 것은 아니다.
WORD = re.compile(r"(?:^|_)(?:MAX|MIN|LIMIT)(?=_|$)|^(?:max|min|limit)(?=[A-Z_]|$)|(?:Max|Min|Limit)(?=[A-Z_]|$)")
TYPE = re.compile(r"\b(?:enum\s+class|struct|class|extension|object|enum)\s+(\w+)[^{\n=]*(?:\([^{]*?\))?[^{\n=]*\{")
LOOP = re.compile(r"\bfor\s*\(?\s*_\s+in\b[^{\n]*|(?<![\w.])repeat\s*\(\s*\w+\s*\)")
RANGE = re.compile(r"(?<![\w.])(\d+)\s*(\.\.\.|\.\.<|\.\.|until\b)\s*(\d+)")
NUMBER = re.compile(r"(?<![\w.])(\d[\d_]*(?:\.\d+)?)L?(?![\w]|\.\d)")


def constants(path, source):
    """(타입 이름, 상수 이름, 값, 줄) 목록."""
    text = strip(source)
    types = [(m.end() - 1, closing(text, m.end() - 1), m.group(1)) for m in TYPE.finditer(text)]
    lines = source.split("\n")
    result = []
    for match in CONSTANT.finditer(text):
        modifiers, name, value = match.groups()
        if {"private", "fileprivate"} & set(modifiers.split()) or not WORD.search(name):
            continue
        line = text.count("\n", 0, match.start(2)) + 1
        if any(ALLOW.search(near) for near in lines[max(line - 2, 0):line]):
            continue
        outer = [t for t in types if t[0] < match.start(2) < t[1]]
        owner = min(outer, key=lambda t: t[1] - t[0])[2] if outer else Path(path).stem
        result.append((owner, name, Decimal(value.replace("_", "")), line))
    return result


def points(value):
    """직전, 정확히, 직후."""
    step = Decimal(1).scaleb(min(value.as_tuple().exponent, 0))
    return [value - step, value, value + step]


def numbers(code, name, value):
    """테스트 코드가 넣거나 기대하는 값."""
    found = set()

    def relative(match):
        offset = Decimal(match.group(2) or "0")
        found.add(value - offset if match.group(1) == "-" else value + offset)
        return " "

    code = re.sub(rf"(?:\b\w+\s*\.\s*)?\b{name}\b(?:\s*([+-])\s*(\d+(?:\.\d+)?))?", relative, code)
    # 도우미의 대기 반복(`for _ in 0 ..< 50`, `repeat(50) {`)은 입력이 아니다.
    code = LOOP.sub(" ", code)
    for first, operator, last in RANGE.findall(code):
        end = int(last) + (operator in ("..", "..."))
        if 0 <= end - int(first) <= 1000:
            found.update(Decimal(n) for n in range(int(first), end))
    code = RANGE.sub(" ", code)
    found.update(Decimal(n.replace("_", "")) for n in NUMBER.findall(code))
    return found


def check(sources, tests):
    """sources: {경로: 코드}, tests: [코드]. 문제 목록을 돌려준다."""
    # `"1000"`처럼 숫자만 있는 문자열은 입력 값이라 남긴다.
    cases = test_cases([re.sub(r'"(\d+(?:\.\d+)?)"', r"\1", t) for t in tests])
    problems = []
    for path, source in sorted(sources.items()):
        for owner, name, value, line in constants(path, source):
            users = {Path(p).stem for p, s in sources.items() if re.search(rf"\b{owner}\b", strip(s))}
            subject = "|".join(sorted({owner} | users))
            found = set()
            for case in cases:
                if re.search(rf"\b(?:{subject})\b", case):
                    found |= numbers(case, name, value)
            missing = [str(p) for p in points(value) if p not in found]
            if missing:
                problems.append(f"{path}:{line}: {owner}.{name} = {value}의 경계 테스트에 {', '.join(missing)}이(가) 없습니다")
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
    for suffix, is_test in (
        (".swift", lambda f: "/Tests/" in f),
        (".kt", lambda f: "/src/test" in f or "/src/androidTest/" in f),
    ):
        all_files = [f for f in files if f.endswith(suffix)]
        sources = {f: read(f) for f in all_files
                   if not is_test(f) and not Path(f).name.startswith("Mock")
                   and "designsystem" not in f and "/YakDesign/" not in f}
        problems += check(sources, [read(f) for f in all_files if is_test(f)])

    for problem in problems:
        print(problem)
    if problems:
        print(f"\n{len(problems)}건. 직전, 정확히, 직후를 넣는 테스트를 더하세요.")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
