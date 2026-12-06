#!/usr/bin/env python3
"""흐름과 승인을 어기거나 컨텍스트를 낭비하는 Claude의 도구 호출을 거절하는 훅. `.claude/settings.json`이 부른다.

표준 입력의 훅 데이터(JSON)를 읽는다. 거절이면 표준 출력에 JSON을 쓰고, 통과이면 아무것도 쓰지 않는다.
훅이 실패하면 Claude Code는 도구 호출을 막지 않는다.

막는 것:
- 원본 자료(design/, dev-kit/, docs/04, docs/05) 수정
- 기본 브랜치에서 앱 코드(ios/, android/, shared/) 수정
- feat 티켓에서 spec이 승인되기 전의 앱 코드 수정
- 승인 ②(.review/approval-2.md의 `- 판정: 통과`) 전의 PR 생성과 병합, `--admin` 병합
- Bash로 규칙 파일(.claude/rules/)을 통째로 출력, 저장된 큰 출력을 범위 없이 다시 읽기
- 정한 형식이 빠진 리뷰어의 응답
"""
import json
import os
import re
import shlex
import subprocess
import sys
from pathlib import Path

TICKET_BRANCH = re.compile(r"([a-z]+)/(\d+)-.+")
FILE_TOOLS = ("Edit", "Write", "NotebookEdit")
ORIGINALS = ("design/", "dev-kit/", "docs/04-native-spec.md", "docs/05-prompts.md")
APP_CODE = ("ios/", "android/", "shared/")
# 앱 폴더 안이지만 하네스 문서라 기본 브랜치에서도 고칠 수 있는 파일이다.
APP_DOCS = ("ios/CLAUDE.md", "android/CLAUDE.md")
# spec과 승인 ①이 있어야 앱 코드를 고칠 수 있는 브랜치의 종류다(docs/guide/flow.md "승인 ①을 건너뛰는 티켓").
SPEC_REQUIRED = ("feat",)
APPROVAL_2 = ".review/approval-2.md"
APPROVED = "- 판정: 통과"
WHOLE_FILE_COMMANDS = ("cat", "bat", "nl", "less", "more")
RULES_FOLDER = ".claude/rules/"
SAVED_OUTPUT_FOLDER = "tool-results"
READ_RANGE = ("offset", "limit", "pages")
COMMAND_SEPARATORS = ";&|()\n"
ENV_ASSIGNMENT = re.compile(r"\w+=")
COMMAND_PREFIXES = ("do", "then", "else", "{", "!", "time", "command")
REVIEWERS = ("ios-reviewer", "android-reviewer", "security-reviewer", "design-reviewer")
REVIEW_HEADINGS = ("## 본 것", "## 수용 기준", "## 지적")
NOT_REVIEWED = "리뷰하지 않음:"

LINE_CONTINUATION = re.compile(r"\\\n")
HEREDOC = re.compile(r"<<-?[ \t]*(['\"]?)(\w+)\1([^\n]*)\n.*?^[ \t]*\2[ \t]*$", re.MULTILINE | re.DOTALL)
QUOTED_OR_COMMENT = re.compile(r"'[^']*'|\"(?:\\.|[^\"\\])*\"|(?<![^\s;&|(])#[^\n]*", re.DOTALL)
GH_PR = r"(?:^|[;&|(\n])[ \t]*(?:\w+=\S*[ \t]+)*gh[ \t]+pr[ \t]+"
PR_CREATE = re.compile(GH_PR + r"(?:create|new)\b")
PR_MERGE = re.compile(GH_PR + r"merge\b")
ADMIN_FLAG = re.compile(r"(?:^|\s)--admin\b")


def git(folder, *args):
    """folder에서 git을 실행한 출력을 돌려준다. 실패하면 None이다."""
    result = subprocess.run(["git", "-C", str(folder), *args], capture_output=True, text=True)
    return result.stdout.strip() if result.returncode == 0 else None


def common_git_folder(folder):
    return git(folder, "rev-parse", "--path-format=absolute", "--git-common-dir")


def in_project(folder):
    """folder가 이 대화의 저장소(워크트리 포함)에 있는지 확인한다."""
    mine = common_git_folder(os.environ.get("CLAUDE_PROJECT_DIR") or ".")
    other = common_git_folder(folder)
    return mine is not None and other is not None and os.path.samefile(mine, other)


def current_branch(folder):
    return git(folder, "symbolic-ref", "--quiet", "--short", "HEAD") or ""


def base_branch(top):
    project = Path(top, "docs/project.md")
    if not project.is_file():
        return "main"
    found = re.search(r"^- 기본 브랜치: *(\S+)", project.read_text(encoding="utf-8"), re.MULTILINE)
    return found.group(1) if found else "main"


def approved_spec(top, number):
    """티켓 번호의 spec이 있고 상태가 승인이면 True다."""
    for spec in Path(top).glob(f"docs/spec/{number}-*.md"):
        if "- 상태: 승인" in spec.read_text(encoding="utf-8").splitlines():
            return True
    return False


def file_reason(data):
    """파일 수정을 거절하는 이유. 통과이면 None이다."""
    tool_input = data.get("tool_input") or {}
    target = tool_input.get("file_path") or tool_input.get("notebook_path")
    if not target:
        return None
    target = Path(os.path.abspath(os.path.join(data.get("cwd") or ".", target)))
    folder = next(parent for parent in target.parents if parent.is_dir())
    top = git(folder, "rev-parse", "--show-toplevel") if in_project(folder) else None
    if top is None:
        return None
    # 절대 경로끼리 비교하지 않는다. 한글 폴더 이름은 같은 폴더도 글자의 조합 방식이 다른 경우가 있다.
    inside = (Path(git(folder, "rev-parse", "--show-prefix") or ".") / target.relative_to(folder)).as_posix()
    if inside.startswith(ORIGINALS):
        return (f"{inside}는 원본 자료라 고칠 수 없습니다(docs/guide/collaboration.md). "
                "어긋남은 모음 티켓에 적으세요.")
    if not inside.startswith(APP_CODE) or inside in APP_DOCS:
        return None
    branch = current_branch(folder)
    if branch == base_branch(top):
        return (f"기본 브랜치({branch})에서는 앱 코드를 고칠 수 없습니다. "
                "next 스킬로 티켓의 워크트리를 만들고 거기서 고치세요.")
    ticket = TICKET_BRANCH.fullmatch(branch)
    if ticket is None:
        return (f"브랜치 이름({branch})이 `종류/번호-요약`이 아니라 티켓을 알 수 없습니다. "
                "next 스킬로 티켓의 워크트리를 만드세요.")
    kind, number = ticket.groups()
    if kind in SPEC_REQUIRED and not approved_spec(top, number):
        return (f"승인 ① 전이라 앱 코드를 고칠 수 없습니다. docs/spec/{number}-*.md가 없거나 상태가 승인이 아닙니다. "
                "work 스킬의 documents.md를 따르세요.")
    return None


def strip_non_code(command):
    """명령에서 실행되지 않는 글자(heredoc 본문, 따옴표 안, 주석)를 지운다."""
    command = HEREDOC.sub(r"\3", LINE_CONTINUATION.sub(" ", command))
    return QUOTED_OR_COMMENT.sub("_", command)


def reads_rule_file_whole(command):
    lexer = shlex.shlex(HEREDOC.sub(r"\3", LINE_CONTINUATION.sub(" ", command)), posix=True,
                        punctuation_chars=COMMAND_SEPARATORS)
    lexer.whitespace = " \t\r"
    lexer.whitespace_split = True
    lexer.commenters = ""
    try:
        words = list(lexer)
    except ValueError:
        return False
    name = None
    for word in words:
        if not word.strip(COMMAND_SEPARATORS):
            name = None
        elif name is None:
            if not ENV_ASSIGNMENT.match(word) and word not in COMMAND_PREFIXES:
                name = word
        elif name in WHOLE_FILE_COMMANDS and RULES_FOLDER in word:
            return True
    return False


def approval_2_passed(folder):
    top = git(folder, "rev-parse", "--show-toplevel")
    review = Path(top, APPROVAL_2) if top else None
    return review is not None and review.is_file() and APPROVED in review.read_text(encoding="utf-8").splitlines()


def bash_reason(data):
    command = (data.get("tool_input") or {}).get("command") or ""
    if reads_rule_file_whole(command):
        return ("Bash로 규칙 파일(.claude/rules/)을 통째로 출력할 수 없습니다. 자동으로 들어오는 규칙과 겹쳐 두 번 실립니다. "
                "Read 도구로 읽으세요.")
    code = strip_non_code(command)
    creates, merges = PR_CREATE.search(code), PR_MERGE.search(code)
    if not (creates or merges):
        return None
    if merges and ADMIN_FLAG.search(code):
        return "`--admin`으로 브랜치 보호를 우회하는 병합은 할 수 없습니다(docs/guide/collaboration.md)."
    folder = data.get("cwd") or "."
    if not in_project(folder) or not TICKET_BRANCH.fullmatch(current_branch(folder)):
        return None
    if approval_2_passed(folder):
        return None
    action = "PR 생성" if creates else "병합"
    return (f"승인 ② 전이라 {action}을 할 수 없습니다. {APPROVAL_2}에 `{APPROVED}`가 없습니다. "
            "work 스킬의 review.md를 따르세요.")


def saved_output_reason(data):
    tool_input = data.get("tool_input") or {}
    if SAVED_OUTPUT_FOLDER not in Path(tool_input.get("file_path") or "").parts:
        return None
    if any(tool_input.get(key) is not None for key in READ_RANGE):
        return None
    return ("저장된 출력을 범위 없이 읽을 수 없습니다. 큰 출력이 통째로 다시 실립니다. "
            "Read에 offset과 limit으로 범위를 주거나 grep으로 필요한 줄만 찾으세요.")


def reviewer_response_reason(agent, response):
    if agent not in REVIEWERS or response.lstrip().startswith(NOT_REVIEWED):
        return None
    lines = {line.strip() for line in response.splitlines()}
    missing = [heading for heading in REVIEW_HEADINGS if heading not in lines]
    if not missing:
        return None
    return (f"리뷰 응답에 빠진 제목: {', '.join(missing)}. 정한 형식의 제목을 그대로 넣어 다시 내세요. "
            f"리뷰를 할 수 없으면 응답을 `{NOT_REVIEWED}`으로 시작하고 이유를 적으세요.")


def decide(data):
    """거절이면 훅의 출력(dict)을, 통과이면 None을 돌려준다."""
    if data.get("hook_event_name") == "SubagentStop":
        response = data.get("last_assistant_message")
        reason = reviewer_response_reason(data.get("agent_type"), response) if response else None
        return {"decision": "block", "reason": reason} if reason else None
    tool = data.get("tool_name")
    if tool in FILE_TOOLS:
        reason = file_reason(data)
    elif tool == "Bash":
        reason = bash_reason(data)
    elif tool == "Read":
        reason = saved_output_reason(data)
    elif tool == "SubagentHandback":
        reason = reviewer_response_reason(data.get("agent_type"), (data.get("tool_input") or {}).get("message") or "")
    else:
        return None
    if reason is None:
        return None
    return {"hookSpecificOutput": {"hookEventName": "PreToolUse", "permissionDecision": "deny",
                                   "permissionDecisionReason": reason}}


if __name__ == "__main__":
    output = decide(json.load(sys.stdin))
    if output:
        print(json.dumps(output, ensure_ascii=False))
