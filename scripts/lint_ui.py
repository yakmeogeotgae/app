#!/usr/bin/env python3
"""앱 규칙 검사. CLAUDE.md, .claude/rules/ios.md, .claude/rules/android.md의 규칙 중 글자로 찾을 수 있는 것을 찾는다.

사용: python3 scripts/lint_ui.py [파일...]   (파일을 주지 않으면 ios/, android/ 전체)
예외: 그 줄이나 바로 윗줄에 `lint-ui: allow <이유>`를 적는다. 이유가 없으면 예외가 되지 않는다.
화면 코드의 `Task {`는 `lint: task-ok <이유>`도 예외로 본다.
파일을 주지 않으면 뷰모델 실패 분기의 테스트(scripts/lint_vm_tests.py)와 한도 상수의 경계 테스트
(scripts/lint_limit_tests.py), 동작 줄이기 테스트(scripts/lint_motion_tests.py)도 본다.
리뷰어는 이 검사가 잡는 것을 다시 지적하지 않는다(docs/guide/review.md).
"""
import re
import subprocess
import sys
from pathlib import Path

import lint_limit_tests
import lint_motion_tests
import lint_vm_tests

ROOT = Path(subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True, text=True,
                           check=True).stdout.strip())
ALLOW = re.compile(r"lint-ui:\s*allow\s+\S")

# dev-kit에서 복사한 토큰 파일은 값을 정의하는 곳이라 검사하지 않는다.
TOKEN_FILES = {p.name for p in (ROOT / "dev-kit/ios/DesignSystem").glob("*.swift")} | \
              {p.name for p in (ROOT / "dev-kit/android/designsystem").glob("*.kt")}

Rule = tuple  # (이름, 정규식, 메시지)

SWIFT = [
    ("직접 쓴 색", r"\bColor\(\s*(red|hue|white|hex|#|\"#|0x)|UIColor\(\s*(red|white|hue)|\bColor\(\s*\.(sRGB|displayP3)",
     "색은 AppColor.*만 쓴다"),
    ("시스템 글꼴", r"\.font\(\s*\.(system|largeTitle|title|title2|title3|headline|body|callout|subheadline|footnote|caption|caption2)\b|Font\.system\(",
     "글자는 .appFont(AppFont.*)만 쓴다"),
    ("직접 쓴 크기", r"\.(padding|cornerRadius|blur|offset)\(\s*[1-9]|\b(spacing|cornerRadius|radius|lineWidth):\s*[1-9]|\.frame\([^)]*\b(width|height|minWidth|minHeight|maxWidth|maxHeight):\s*[1-9]",
     "간격·모서리·크기는 Space.*, Radius.*, AppLayout 토큰만 쓴다"),
    ("시스템 다이얼로그", r"\.(alert|confirmationDialog|actionSheet)\(", "AppDialog를 쓴다"),
    ("기본 내비게이션 바", r"\.navigationTitle\(|\.toolbar\s*\{", "AppTopBar를 쓴다"),
    ("기본 탭 바", r"\bTabView\b", "AppTabBar를 쓴다"),
    ("ObservableObject", r"\bObservableObject\b|@Published\b|@StateObject\b|@ObservedObject\b|@EnvironmentObject\b",
     "@Observable 뷰모델을 쓴다"),
    ("AnyView", r"\bAnyView\b", "@ViewBuilder나 some View를 쓴다"),
    ("print", r"(?<![\w.])print\(", "Logger(OSLog)를 쓴다"),
    ("DispatchQueue", r"\bDispatchQueue\.", "async/await를 쓴다"),
    ("직접 읽은 현재 시각", r"(?<![\w.])Date\(\)|\bDate\.now\b", "주입한 Clock에서 읽는다"),
    ("기기 시간대", r"\b(TimeZone|Calendar)\.current\b|\.autoupdatingCurrent\b|\b\w*([tT]imeZone|[cC]alendar)\b.*(\?\?|[:=,(?]|\breturn)\s*\.current\b",
     "날짜는 FamilyCalendar(Asia/Seoul)로 다룬다"),
    ("기본 UserDefaults", r"UserDefaults\.standard", "App Group의 UserDefaults(suiteName:)를 쓴다"),
    ("강제 실행", r"\btry!|\bfatalError\(", "오류를 AppError로 바꿔 처리한다"),
    ("@unchecked Sendable", r"@unchecked\s+Sendable|nonisolated\(unsafe\)", "Sendable을 지킨다. 꼭 필요하면 이유를 적는다"),
]

KOTLIN = [
    ("직접 쓴 색", r"\bColor\(\s*0x|\bColor\(\s*red\s*=|Color\.parseColor\(|\bColor\(\s*\d", "색은 YakTheme.colors.*만 쓴다"),
    ("직접 쓴 크기", r"(?<![\w.])([1-9]\d*(\.\d+)?|0\.\d*[1-9]\d*)\.(dp|sp)\b", "Space.*, AppShapes.*, Sizes.*, AppType.* 토큰만 쓴다"),
    ("Material 기본 부품", r"(?<![\w.])(AlertDialog|BasicAlertDialog|TextField|OutlinedTextField|FilterChip|InputChip|TimePicker|TimeInput|NavigationBar|NavigationBarItem|TopAppBar|CenterAlignedTopAppBar|Snackbar)\(",
     "14-components.md대로 직접 그린 부품을 쓴다"),
    ("디버그 로그", r"\bLog\.(v|d|i)\(|(?<![\w.])println\(", "사용자 값을 로그에 남기지 않는다"),
    ("GlobalScope", r"\bGlobalScope\b|\brunBlocking\b", "viewModelScope를 쓴다"),
    ("하드코딩한 디스패처", r"\bDispatchers\.(IO|Default|Unconfined)\b", "디스패처는 Hilt로 주입받는다"),
    ("직접 읽은 현재 시각", r"System\.currentTimeMillis\(\)|\b(LocalDateTime|LocalDate|LocalTime|Instant|ZonedDateTime|OffsetDateTime)\.now\(\s*\)",
     "주입한 Clock에서 읽는다"),
    ("기기 시간대",
     r"\bZoneId\.systemDefault\(|\bTimeZone\.getDefault\(|\bClock\.systemDefaultZone\(|\bCalendar\.getInstance\(\s*(Locale\b[^)]*)?\)",
     "날짜는 가족 시간대(Asia/Seoul)로 다룬다"),
    ("!!", r"!!(?!=)", "null을 처리한다"),
    ("SharedPreferences", r"\bgetSharedPreferences\(|\bSharedPreferences\b", "DataStore를 쓴다"),
]

XML = [
    ("평문 통신", r"usesCleartextTraffic\s*=\s*\"true\"|cleartextTrafficPermitted\s*=\s*\"true\"", "HTTPS만 쓴다"),
    ("ATS 예외", r"NSAllowsArbitraryLoads</key>\s*<true", "ATS 예외를 켜지 않는다"),
]

# UI에는 이모지를 쓰지 않는다(CLAUDE.md). 잔소리의 사용자 입력은 데이터라 코드에 나오지 않는다.
EMOJI = re.compile("[\U0001F300-\U0001FAFF\U00002600-\U000027BF\U0001F000-\U0001F2FF\U0001F900-\U0001F9FF⭐⭕‼⁉]")


def targets(argv):
    if argv:
        return [ROOT / a for a in argv]
    files = subprocess.run(["git", "ls-files", "--cached", "--others", "--exclude-standard", "ios", "android"],
                           cwd=ROOT, capture_output=True, text=True, check=True).stdout.split()
    return [ROOT / f for f in files]


def is_test(path):
    """테스트 코드인지 본다. iOS는 이름이 Tests로 끝나는 폴더나 파일, Android는 src/test와 src/androidTest다."""
    text = path.as_posix()
    return any(part.endswith("Tests") for part in path.parts) or path.stem.endswith("Tests") \
        or "/src/test/" in text or "/src/androidTest/" in text


def rules_for(path):
    if path.name in TOKEN_FILES or is_test(path):
        return []
    if path.suffix == ".swift":
        return SWIFT
    if path.suffix == ".kt":
        return KOTLIN
    if path.suffix in (".xml", ".plist"):
        return XML
    return []


def strip_comment(line, suffix):
    if suffix in (".swift", ".kt"):
        return re.sub(r"//.*$", "", line)
    return line


def preview_lines(lines):
    """#Preview, @Preview 블록의 줄 번호(0부터)를 모은다. 어노테이션부터 본문의 중괄호가 닫히는 줄까지다."""
    skipped, depth, inside, opened = set(), 0, False, False
    for index, line in enumerate(lines):
        if not inside and re.match(r"\s*(#Preview\b|@Preview\b)", line):
            inside, opened, depth = True, False, 0
        if not inside:
            continue
        code = strip_comment(re.sub(r'"(\\.|[^"\\])*"', '""', line), ".swift")  # 문자열의 중괄호는 세지 않는다
        if not opened and not code.strip():  # 중괄호 본문이 없는 함수다
            inside = False
            continue
        skipped.add(index)
        opened = opened or "{" in code
        depth += code.count("{") - code.count("}")
        expression = not opened and re.search(r"\bfun\b.*\)\s*(:\s*\w+\s*)?=", code)  # `fun P() = Sample()`
        inside = not (expression or (opened and depth <= 0))
    return skipped


def date_pickers_without_time_zone(lines):
    """DatePicker는 시간대를 환경값으로만 받는다. 파일에 `.environment(\\.timeZone, ...)`이 없으면 기기 시간대로 보인다."""
    code = [strip_comment(line, ".swift") for line in lines]
    previews = preview_lines(lines)  # 프리뷰에만 준 시간대는 앱 코드를 면제하지 않는다. 판정은 파일 단위다.
    if any(re.search(r"\.environment\(\s*\\\.timeZone\b", line)
           for index, line in enumerate(code) if index not in previews):
        return []
    return [(index + 1, "기기 시간대", "DatePicker에 .environment(\\.timeZone, ...)으로 가족 시간대를 준다")
            for index, line in enumerate(code)
            if re.search(r"(?<![\w.])DatePicker\(", line)
            and not (ALLOW.search(lines[index]) or (index > 0 and ALLOW.search(lines[index - 1])))]


# Release 빌드에 목이 들어가지 않게 한다(#56). iOS는 `#if DEBUG` 안, Android는 debug 소스 세트에서만 쓴다. 테스트와 프리뷰는 된다.
MOCK = re.compile(r"\b(MockApiClient|MockSocialLoginClient)\b")
MOCK_DEFINITION = re.compile(r"(YakKit/Sources/YakCore/API|core/data/src/main/.*/api)/Mock\w+\.(swift|kt)$")
ANDROID_DEBUG_ONLY = re.compile(r"/src/(debug|test|testDebug|androidTest)/")


def release_lines(lines, suffix):
    """Release에도 컴파일되는 코드의 (줄 번호, 코드). 주석, 문자열, Swift의 DEBUG 분기는 뺀다."""
    # 문자열과 주석을 한 번에 훑어, 문자열 속의 `/*`나 `//`를 주석으로 보지 않는다. 줄 수는 그대로 둔다.
    code = re.sub(r'"(\\.|[^"\\\n])*"|//[^\n]*|/\*.*?\*/', lambda m: '""' + "\n" * m.group().count("\n"),
                  "\n".join(lines), flags=re.S).split("\n")
    stack = []  # `#if`마다 [지금 분기가 DEBUG에서만인지, 조건이 `!DEBUG`인지]
    for index, line in enumerate(code):
        directive = re.match(r"\s*#(if|elseif|else|endif)\b(.*)", line) if suffix == ".swift" else None
        if not directive:
            if not any(debug for debug, _ in stack):
                yield index, line
            continue
        keyword, condition = directive.group(1), directive.group(2).strip()
        debug = bool(re.fullmatch(r"DEBUG(\s*&&[^|]*)?", condition))
        if keyword == "if":
            stack.append([debug, condition == "!DEBUG"])
        elif stack and keyword == "elseif":
            stack[-1] = [debug, False]
        elif stack and keyword == "else":
            stack[-1][0] = stack[-1][1]
        elif stack:
            stack.pop()


def release_mocks(path, lines):
    text = path.as_posix()
    if path.suffix not in (".swift", ".kt") or is_test(path) or MOCK_DEFINITION.search(text) \
            or (path.suffix == ".kt" and ANDROID_DEBUG_ONLY.search(text)):
        return []
    previews = preview_lines(lines)
    return [(index + 1, "목 API", "목은 `#if DEBUG` 안(Android는 src/debug)이나 테스트·프리뷰에서만 쓴다")
            for index, code in release_lines(lines, path.suffix)
            if MOCK.search(code) and index not in previews
            and not (ALLOW.search(lines[index]) or (index > 0 and ALLOW.search(lines[index - 1])))]


# 화면의 body에서 문자열을 조합하지 않는다(.claude/rules/ios.md, #77). 뷰모델이 만든 값을 읽는다.
# 지적이 나온 형태(*Screen.swift의 String(localized:))만 본다. Text("키 \(값)")와 시트 파일은 검사하지 않고 리뷰어가 본다.
# Android는 검사하지 않는다. stringResource의 인자는 리소스의 자리 채우기이고, 화면의 `$` 문자열은 대부분 testTag와 key라 글자로 가릴 수 없다.
LOCALIZED = re.compile(r"String\(\s*localized:")


def call_body(code, start):
    """`start`가 속한 괄호가 닫히는 곳까지의 코드. 삼항 연산자로 고른 문자열도 그 안에 있다."""
    depth = 1
    for position in range(start, len(code)):
        depth += {"(": 1, ")": -1}.get(code[position], 0)
        if depth == 0:
            return code[start:position]
    return code[start:]


def screen_interpolations(path, lines):
    if path.suffix != ".swift" or "Features" not in path.parts or not path.name.endswith("Screen.swift") \
            or is_test(path):
        return []
    previews = preview_lines(lines)
    code = "\n".join(strip_comment(line, ".swift") for line in lines)  # 호출이 여러 줄이어도 찾는다
    found = []
    for match in LOCALIZED.finditer(code):
        if "\\(" not in call_body(code, match.end()):
            continue
        index = code.count("\n", 0, match.start())
        if index not in previews and not (ALLOW.search(lines[index])
                                          or (index > 0 and ALLOW.search(lines[index - 1]))):
            found.append((index + 1, "화면의 문자열 조합", "String(localized:)에 값을 끼우는 일은 뷰모델에서 한다"))
    return found


# 화면이 `.task` 밖에서 시작한 Task는 화면이 사라져도 취소되지 않는다(.claude/rules/ios.md 동시성, #71).
# Android는 보지 않는다. `rememberCoroutineScope()`의 작업은 Composable이 사라지면 취소된다.
# 화면 코드는 ios/App에서 뷰모델을 뺀 전부다. 파일 이름이 `*Screen.swift`가 아닌 곳에도 View가 있다(DoseSheets.swift 등).
SCREEN_FILE = re.compile(r"(^|/)ios/App/.*(?<!ViewModel)\.swift$")
UNSTRUCTURED_TASK = re.compile(r"(?<![\w.])Task(\.(detached|init))?\s*(<[^<>{}]*>)?\s*(\([^(){}]*\))?\s*\{")
TASK_OK = re.compile(r"lint:\s*task-ok\s+\S")


def screen_tasks(path, lines):
    if not SCREEN_FILE.search(path.as_posix()) or is_test(path):
        return []
    previews = preview_lines(lines)
    return [(index + 1, "화면의 Task",
             "`.task(id:)`나 뷰모델이 들고 있는 Task를 쓴다. 화면을 떠나도 끝나야 하면 `// lint: task-ok <이유>`를 적는다")
            for index, code in release_lines(lines, path.suffix)
            if UNSTRUCTURED_TASK.search(code) and index not in previews
            and not any(TASK_OK.search(line) or ALLOW.search(line) for line in lines[max(index - 1, 0):index + 1])]


# 화면과 부품은 화이트·다크 `#Preview`를 둔다(.claude/rules/ios.md 접근성, #85).
# ios/App/Flow는 화면을 잇는 배선이라 보지 않는다. 토큰 파일은 rules_for가 뺀다.
PART_FILE = re.compile(r"(^|/)ios/(App/(?!Flow/)|YakKit/Sources/YakDesign/).*\.swift$")
VIEW_STRUCT = re.compile(r"\bstruct\s+\w+\s*(<.*>)?\s*:[^{]*\bView\b")


def missing_preview(path, lines):
    if not PART_FILE.search(path.as_posix()):
        return []
    view = next((index for index, line in enumerate(lines)
                 if VIEW_STRUCT.search(strip_comment(line, ".swift"))), None)
    if view is None or any(ALLOW.search(line) for line in lines[max(view - 1, 0):view + 1]):
        return []
    previews = preview_lines(lines)
    starts = [index for index in sorted(previews) if re.match(r"\s*#Preview\b", lines[index])]
    dark = [any(re.search(r"\.dark\b", strip_comment(lines[index], ".swift"))
                for index in previews if start <= index < end)
            for start, end in zip(starts, starts[1:] + [len(lines)])]
    if True in dark and False in dark:  # `.dark`를 주지 않은 프리뷰가 화이트다
        return []
    return [(view + 1, "프리뷰", "화면과 부품에는 화이트·다크 `#Preview`를 둔다")]


# 마스코트 그림은 `Mascot` 부품만 쓴다(#62). 크기와 바닥 그림자를 한곳에서 정한다.
MASCOT_IMAGE = re.compile(r'"mascot_|\.mascot(Happy|Cheer|Sleep|Sad|Worry)\w*|R\.drawable\.mascot_|@drawable/mascot_'
                          r"|\.drawable\(")  # `drawable()` 함수는 `MascotMood`에만 있다
MASCOT_PART = re.compile(r"(YakDesign/Components/Mascot\.swift|core/designsystem/src/main/.*/component/Mascot\.kt)$")
MASCOT_CALL = re.compile(r"(?<![\w.])Mascot\(")
# `size:` 인자(다음 쉼표까지) 안의 숫자. 삼항 연산자의 숫자도 잡는다
LITERAL_SIZE = re.compile(r"\bsize:[^,]*?(?<![\w.])\d")


def mascot_uses(path, lines):
    if path.suffix not in (".swift", ".kt", ".xml") or path.name in TOKEN_FILES or is_test(path) \
            or MASCOT_PART.search(path.as_posix()):
        return []
    code = [strip_comment(line, path.suffix) for line in lines]
    found = [(index + 1, "마스코트 그림", "`Mascot` 부품을 쓴다(14-components.md 9절)")
             for index, line in enumerate(code) if MASCOT_IMAGE.search(line)]
    if path.suffix == ".swift":  # Kotlin의 `.dp` 숫자는 '직접 쓴 크기'가 잡는다
        whole = "\n".join(code)
        found += [(whole.count("\n", 0, match.start()) + 1, "마스코트 크기", "`Mascot`의 크기는 토큰으로 준다")
                  for match in MASCOT_CALL.finditer(whole)
                  if LITERAL_SIZE.search(call_body(whole, match.end()))]
    return [f for f in found if not (ALLOW.search(lines[f[0] - 1]) or (f[0] > 1 and ALLOW.search(lines[f[0] - 2])))]


# 내보낸 컴포넌트는 `.claude/rules/android.md`의 허용 목록뿐이다(#144). 목록을 바꾸면 그 규칙과 함께 바꾼다.
# 예외 주석을 받지 않는다. 소스의 매니페스트만 보고, 라이브러리에서 병합되는 것은 보지 않는다.
EXPORTED_ALLOWED = {
    ("activity", ".MainActivity"),  # 런처
    ("service", ".platform.YakMessagingService"),  # FCM
    ("activity", "com.kakao.sdk.auth.AuthCodeHandlerActivity"),
    ("activity", ".platform.AppleRedirectActivity"),
}
COMPONENT = re.compile(r"""<(activity|activity-alias|service|receiver|provider)(?=[\s/>])(?:[^<>"']|"[^"]*"|'[^']*')*>""")


def attribute(tag, name):
    return re.search(rf"""\bandroid:{name}\s*=\s*(["'])(.*?)\1""", tag, re.S)


def exported_components(path, lines):
    if path.name != "AndroidManifest.xml" or is_test(path):
        return []
    code = re.sub(r"<!--.*?-->", lambda m: "\n" * m.group().count("\n"), "\n".join(lines), flags=re.S)
    found = []
    for match in COMPONENT.finditer(code):
        exported = attribute(match.group(), "exported")
        name = attribute(match.group(), "name")
        name = name.group(2) if name else ""
        if exported and exported.group(2) != "false" and (match.group(1), name) not in EXPORTED_ALLOWED:
            line = code.count("\n", 0, match.start() + exported.start()) + 1
            found.append((line, "내보낸 컴포넌트", f"허용 목록(.claude/rules/android.md)에 없는 컴포넌트다: {name}. exported를 false로 둔다(예외 주석은 받지 않는다)"))
    return found


def check(path):
    rules = rules_for(path)
    emoji = path.suffix in (".swift", ".kt", ".xml", ".xcstrings", ".strings") and not is_test(path)
    if not rules and not emoji:
        return []
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except (UnicodeDecodeError, FileNotFoundError):
        return []
    found = []
    whole = "\n".join(lines)
    for index, line in enumerate(lines):
        allowed = ALLOW.search(line) or (index > 0 and ALLOW.search(lines[index - 1]))
        if allowed:
            continue
        code = strip_comment(line, path.suffix)
        for name, pattern, message in rules:
            if re.search(pattern, code):
                found.append((index + 1, name, message))
        if emoji and EMOJI.search(code):
            found.append((index + 1, "이모지", "UI에 이모지를 쓰지 않는다"))
    if rules is SWIFT:
        found.extend(date_pickers_without_time_zone(lines))
    found.extend(release_mocks(path, lines))
    found.extend(mascot_uses(path, lines))
    found.extend(screen_interpolations(path, lines))
    found.extend(screen_tasks(path, lines))
    found.extend(exported_components(path, lines))
    if rules is SWIFT:
        found.extend(missing_preview(path, lines))
    if rules is SWIFT or rules is KOTLIN:
        previews = preview_lines(lines)
        found = [f for f in found if not (f[1] == "기기 시간대" and f[0] - 1 in previews)]
    if path.suffix == ".plist":
        for name, pattern, message in XML:
            if re.search(pattern, whole) and not ALLOW.search(whole):
                found.append((1, name, message))
    return found


def main(argv):
    problems = 0
    for path in targets(argv):
        if not path.is_file():
            continue
        for line, name, message in check(path):
            print(f"{path.relative_to(ROOT)}:{line}: [{name}] {message}")
            problems += 1
    if problems:
        print(f"\n{problems}건. 고치거나, 꼭 필요하면 그 줄에 `lint-ui: allow <이유>`를 적는다.")
    # 전체를 볼 때는 테스트 검사 셋도 본다. CI의 lint 작업은 이 파일만 부른다.
    tests_failed = 0 if argv else lint_vm_tests.main() + lint_limit_tests.main() + lint_motion_tests.main()
    return 1 if problems or tests_failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
