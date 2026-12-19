#!/usr/bin/env python3
"""지금 티켓의 spec에 적은 수용 기준마다 테스트가 있는지 본다(docs/guide/flow.md "검사로 올리기").

사용: python3 scripts/lint_ac_tests.py [티켓 번호]

- 티켓 번호는 브랜치 이름 `종류/번호-요약`에서 읽는다(PR의 CI는 `GITHUB_HEAD_REF`). 번호나 spec이 없으면 통과한다.
- 대상은 `docs/spec/번호-*.md`의 "## 수용 기준" 표다. 테스트 이름의 `#번호 AC-n`을 센다.
  iOS는 `@Test("… [#번호 AC-n]")`, Kotlin은 백틱 이름이다. 흐름 테스트(XCTest UI)는 이름에 기호를 쓸 수 없어
  파일의 주석과 단언 메시지를 센다.
- 상황 칸 맨 앞의 표시: `[화면]`, `[문서]`는 테스트가 필요 없다. `[iOS]`, `[Android]`는 그 앱의 테스트만 센다.
  `[단위]`는 화면 이동처럼 보여도 흐름 테스트를 요구하지 않는다.
- 상황이나 결과에 뒤로 가기, 다른 화면으로 가기·돌아오기가 있으면 흐름 테스트도 있어야 한다(.claude/rules/testing.md).
- Android 티켓은 iOS 짝 티켓의 번호(`#짝 AC-n`)를 쓴 Android 테스트도 센다.

한계: 태그만 본다. 테스트가 그 기준을 실제로 확인하는지, 흔한 말이 아닌 화면 이동은 리뷰어가 본다.
"""
import os
import re
import subprocess
import sys
from pathlib import Path

SECTION = re.compile(r"^## 수용 기준[^\n]*\n(.*?)(?=^## |\Z)", re.M | re.S)
ROW = re.compile(r"^\|\s*(AC-\d+[a-z]?(?:\s*~\s*(?:AC-)?\d+)?)\s*(?:\((?:Android|iOS)\))?\s*\|(.*)$", re.M)
MARKERS = re.compile(r"^\s*((?:\[[^\]]*\]\s*)*)")
NAVIGATION = re.compile(r"뒤로 (?:가|간)|(?:화면|탭|설정|목록|상세)(?:\([^)]*\))?(?:으)?로 (?:돌아|간다|가고|가며)")
# `#7 AC-1·2, AC-4~AC-6, DOSE-3`에서 번호 7과 그 뒤의 AC 목록. `백엔드 spec 65 AC-5`는 먼저 지운다.
TAG = re.compile(r"#(\d+)([^#\[\]()\"`\n]*)")
OTHER_SPEC = re.compile(r"spec \d+ AC-\d+[a-z]?(?:\s*[·~]\s*(?:AC-)?\d+[a-z]?)*")
ACS = re.compile(r"AC-(\d+[a-z]?(?:\s*[·~]\s*(?:AC-)?\d+[a-z]?)*)")
SWIFT_NAME = re.compile(r'^[ \t]*@Test\(\s*"((?:\\.|[^"\\\n])*)"', re.M)
KOTLIN_NAME = re.compile(r"^[^\n/*]*\bfun\s+`([^`\n]+)`", re.M)
PAIR = re.compile(r"짝[^`\n]{0,10}`docs/spec/(\d+)-|docs/spec/(\d+)-[^`\n]*`\(iOS 짝")


def ticket_of(branch):
    match = re.match(r"[a-z]+/(\d+)-", branch)
    return int(match.group(1)) if match else None


def expand(numbers):
    """`1·2~4` → {"1", "2", "3", "4"}."""
    found = set()
    for part in numbers.split("·"):
        ends = [e.strip().removeprefix("AC-") for e in part.split("~")]
        found.update(ends)
        if len(ends) == 2 and all(e.isdigit() for e in ends):
            found.update(map(str, range(int(ends[0]), int(ends[1]) + 1)))
    return found


def tags(texts):
    """{(티켓, AC 번호)}."""
    return {(int(ticket), number)
            for text in texts
            for ticket, rest in TAG.findall(OTHER_SPEC.sub("", text))
            for numbers in ACS.findall(rest)
            for number in expand(numbers)}


def criteria(spec):
    """{AC 번호: 그 행의 상황 칸부터}."""
    section = SECTION.search(spec)
    rows = {}
    for label, rest in ROW.findall(section.group(1) if section else ""):
        for number in sorted(expand(label.removeprefix("AC-")), key=lambda n: (len(n), n)):
            rows[number] = rest
    return rows


def collect(tests):
    """{(앱, 흐름 테스트인지): 태그}."""
    found = {(app, flow): set() for app in ("iOS", "Android") for flow in (False, True)}
    for path, source in tests.items():
        if path.startswith("ios/") and "Tests/" in path and path.endswith(".swift"):
            flow = "UITests/" in path
            names = [source] if flow else SWIFT_NAME.findall(source)
            found["iOS", flow] |= tags(names)
        elif path.startswith("android/") and "/src/test" in path and path.endswith(".kt"):
            found["Android", "/flow/" in path] |= tags(KOTLIN_NAME.findall(source))
    return found


def check(ticket, specs, tests):
    """specs: {파일 이름: 내용}, tests: {경로: 코드}. 문제 목록을 돌려준다."""
    by_ticket = {int(name.split("-")[0]): (name, text) for name, text in specs.items() if name.split("-")[0].isdigit()}
    if ticket not in by_ticket:
        return []
    name, spec = by_ticket[ticket]
    rows = criteria(spec)
    if not rows:
        return [f"docs/spec/{name}: 수용 기준 표(`| AC-n |`)를 찾지 못했습니다"]
    pair = PAIR.search(spec) if "-android-" in name else None
    pair = int(pair.group(1) or pair.group(2)) if pair else None
    found = collect(tests)

    problems = []
    for number, row in rows.items():
        # `#5의 AC-1~AC-9와 같다`처럼 넘긴 행은 짝 spec의 그 행으로 판단한다.
        delegated = re.search(r"#(\d+)의 AC-", row)
        if delegated and int(delegated.group(1)) in by_ticket:
            pair = int(delegated.group(1))
            row = criteria(by_ticket[pair][1]).get(number, row)
        markers = MARKERS.match(row).group(1)
        if "[화면]" in markers or "[문서]" in markers:
            continue
        apps = [app for app in ("iOS", "Android") if f"[{app}]" in markers]
        if "-android-" in name:
            apps = ["Android"]
        apps = apps or ["iOS", "Android"]
        wanted = {(ticket, number)} | ({(pair, number)} if pair and "-android-" in name else set())
        flows = set().union(*(found[app, True] for app in apps))
        units = set().union(*(found[app, False] for app in apps))
        if not wanted & (flows | units):
            problems.append(f"docs/spec/{name}: AC-{number} 테스트가 없습니다 (테스트 이름에 #{ticket} AC-{number})")
        elif "[단위]" not in markers and NAVIGATION.search(row.rsplit("|", 2)[0]) and not wanted & flows:
            problems.append(f"docs/spec/{name}: AC-{number} 화면 이동의 흐름 테스트가 없습니다")
    return problems


def main():
    def git(*args):
        return subprocess.run(["git", *args], capture_output=True, text=True, check=True).stdout.strip()

    root = Path(git("rev-parse", "--show-toplevel"))
    if len(sys.argv) > 1:
        ticket = int(sys.argv[1])
    else:
        ticket = ticket_of(os.environ.get("GITHUB_HEAD_REF") or git("rev-parse", "--abbrev-ref", "HEAD"))
    if ticket is None:
        return 0

    def read(path):
        return path.read_text(encoding="utf-8")

    specs = {f.name: read(f) for f in (root / "docs/spec").glob("*.md")}
    files = git("-C", str(root), "ls-files", "--cached", "--others", "--exclude-standard", "ios", "android")
    tests = {f: read(root / f) for f in files.split("\n") if f.endswith((".swift", ".kt")) and (root / f).is_file()}
    problems = check(ticket, specs, tests)

    for problem in problems:
        print(problem)
    if problems:
        print(f"\n{len(problems)}건. 테스트를 더하거나, 테스트로 확인하지 않는 기준이면 spec에 표시를 적으세요"
              "(docs/guide/documents.md \"spec\").")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
