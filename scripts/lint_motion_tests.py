#!/usr/bin/env python3
"""반복·이동 움직임이 있는 파일마다 동작 줄이기를 켠 부품 테스트가 있는지 본다(docs/guide/flow.md "검사로 올리기").

사용: python3 scripts/lint_motion_tests.py

- 대상은 `rememberInfiniteTransition`, `animateTo`, `slideIn…`, `animateItem`, `phaseAnimator`, `keyframeAnimator`,
  `repeatForever`, `.move(edge:)`처럼 반복하거나 옮기는 움직임을 쓰는 앱 코드 파일이다.
- 그 파일의 테스트는 본문이나 도우미에 파일에 선언한 부품(타입, 대문자나 `remember`로 시작하는 함수)의 이름이 있고
  동작 줄이기를 켜는 `@Test`다(.claude/rules/testing.md "동작 줄이기").
  iOS는 `.environment(\\._accessibilityReduceMotion, true)`, Android는 `setReduceMotion(true)`나
  `ANIMATOR_DURATION_SCALE, 0f`다. 판정 함수에 `reduceMotion = true`를 넣는 것은 세지 않는다.
- 꼭 필요하면 움직임의 줄이나 바로 윗줄에 `lint-motion: allow <이유>`를 적는다.

한계: 파일 단위로 본다. 다음은 잡지 못한다. 리뷰어가 본다.
- 한 파일에 움직임이 여럿일 때 하나의 테스트가 빠진 것.
- 켜기만 하고 움직임이 없는 것을 확인하지 않는 테스트.
- 위 목록에 없는 방법의 움직임(`withAnimation`, `animate*AsState` 등).
"""
import re
import subprocess
import sys
from pathlib import Path

from lint_vm_tests import strip, test_cases

# 검사를 만들 때(#130) 테스트가 없던 파일. 테스트를 쓰면 지운다. 새 파일은 더하지 않는다.
KNOWN = {
    "android/app/src/main/java/app/yakmeogeotgae/feature/start/SplashScreen.kt",
    "android/app/src/main/java/app/yakmeogeotgae/feature/today/TodayScreen.kt",
    "android/core/designsystem/src/main/java/app/yakmeogeotgae/core/designsystem/component/AppEntrance.kt",
    "android/core/designsystem/src/main/java/app/yakmeogeotgae/core/designsystem/component/AppSheet.kt",
    "android/core/designsystem/src/main/java/app/yakmeogeotgae/core/designsystem/component/AppToast.kt",
    "android/core/designsystem/src/main/java/app/yakmeogeotgae/core/designsystem/component/DoneMascotPop.kt",
    "ios/App/Features/Today/TodayScreen.swift",
    "ios/YakKit/Sources/YakDesign/Components/AppEntrance.swift",
    "ios/YakKit/Sources/YakDesign/Components/DoneMascotPop.swift",
    "ios/YakKit/Sources/YakDesign/Components/DoseRow.swift",
    "ios/YakKit/Sources/YakDesign/Components/MascotRefresh.swift",
    "ios/YakKit/Sources/YakDesign/Components/PawBurst.swift",
    "ios/YakKit/Sources/YakDesign/Components/Skeleton.swift",
}
ALLOW = re.compile(r"lint-motion:\s*allow\s+\S")
MOTION = {
    ".kt": re.compile(r"\b(?:rememberInfiniteTransition|infiniteRepeatable|animateItem|slideIn\w*|slideOut\w*)\s*\("
                      r"|\.animateTo\s*\("),
    ".swift": re.compile(r"\b(?:phaseAnimator|keyframeAnimator|repeatForever)\b|\.move\(\s*edge\b"
                         r"|\bTimelineView\(\s*\.animation\b"),
}
SUBJECT = {
    ".kt": re.compile(r"\b(?:class|object|interface)\s+(\w+)"
                      r"|\bfun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?([A-Z]\w*|remember\w+)\s*\("),
    ".swift": re.compile(r"\b(?:struct|class|enum|actor)\s+(\w+)"),
}
REDUCED = {
    ".kt": re.compile(r"\bsetReduceMotion\(\s*(?:on\s*=\s*)?true\s*\)|\bANIMATOR_DURATION_SCALE\s*,\s*0f?\s*\)"),
    # 도우미가 값을 넘겨받으면(`dotAlphas(reduceMotion: true)`) 밑줄 키와 `true`가 따로 있다.
    ".swift": re.compile(r"_accessibilityReduceMotion\s*,\s*true\b"
                         r"|(?=[\s\S]*_accessibilityReduceMotion\s*,\s*reduceMotion\b)[\s\S]*?\breduceMotion:\s*true\b"),
}


def movements(source, suffix):
    """허용하지 않은 움직임의 줄 번호."""
    lines = source.split("\n")
    code = strip(source).split("\n")
    return [number for number, line in enumerate(code, 1)
            if MOTION[suffix].search(line) and not line.lstrip().startswith("import ")
            and not any(ALLOW.search(near) for near in lines[max(number - 2, 0):number])]


def check(sources, tests, known=frozenset()):
    """sources: {경로: 코드}, tests: {확장자: [코드]}. 문제 목록을 돌려준다. known은 알고도 남긴 경로다."""
    cases = {suffix: test_cases(codes) for suffix, codes in tests.items()}
    problems = []
    missing = set()
    for path, source in sorted(sources.items()):
        suffix = Path(path).suffix
        found = movements(source, suffix)
        if not found:
            continue
        declared = SUBJECT[suffix].findall(strip(source))
        names = {n for match in declared for n in (match if isinstance(match, tuple) else (match,)) if n}
        subject = re.compile(rf"\b(?:{'|'.join(sorted(names | {Path(path).stem}))})\b")
        if not any(subject.search(c) and REDUCED[suffix].search(c) for c in cases.get(suffix, [])):
            missing.add(path)
            if path not in known:
                problems.append(f"{path}:{found[0]}: 움직임이 있지만 동작 줄이기를 켠 {Path(path).stem} 테스트가 없습니다")
    problems += [f"{path}: KNOWN에서 지우세요(테스트가 생겼거나 움직임이 없어졌어요)" for path in sorted(set(known) - missing)]
    return problems


def main():
    root = Path(subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True, text=True,
                               check=True).stdout.strip())
    files = subprocess.run(["git", "ls-files", "--cached", "--others", "--exclude-standard", "ios", "android"],
                           cwd=root, capture_output=True, text=True, check=True).stdout.split("\n")
    files = [f for f in files if Path(f).suffix in MOTION and (root / f).is_file()]

    def read(f):
        return (root / f).read_text(encoding="utf-8")

    def is_test(f):
        return "/Tests/" in f or "/src/test" in f or "/src/androidTest/" in f

    # `Motion` 토큰 파일은 정의만 한다.
    sources = {f: read(f) for f in files if not is_test(f) and Path(f).stem != "Motion"}
    tests = {suffix: [read(f) for f in files if is_test(f) and f.endswith(suffix)] for suffix in MOTION}
    problems = check(sources, tests, KNOWN)

    for problem in problems:
        print(problem)
    if problems:
        print(f"\n{len(problems)}건. 동작 줄이기를 켜고 움직임이 없는 것을 확인하는 부품 테스트를 더하세요.")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
