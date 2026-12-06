---
name: tickets
description: "docs/05-prompts.md의 단계와 명세를 읽고 에픽과 티켓을 나누고 GitHub Issues에 등록한다. 처음 한 번 전체를 등록하고, 이후에는 빠진 티켓을 더하거나 큰 티켓을 나눈다. 사용자가 '티켓 만들어', '에픽 나눠', '이슈 발행', '티켓 나눠'라고 하면 사용한다. 티켓을 골라 시작하는 일은 next를 쓴다."
---

# 에픽, 티켓 나누기

등록 방법과 라벨은 `docs/project.md`의 "티켓"을 따른다. 승인은 AI가 한다(ADR-0013).

## Workflow
1. 이미 있는 에픽과 티켓을 읽는다(`gh issue list --state all --limit 200`). 같은 것을 다시 만들지 않는다.
2. 라벨이 없으면 만든다: `epic`, `ticket`, `ios`, `android`, `both`, `needs-human`, 그리고 종류 라벨(feat, fix, chore, docs, refactor, test, style, perf, ci, build, revert).
3. 처음이면 [catalog.md](references/catalog.md)의 에픽과 티켓을 등록한다. 이후에는 필요한 티켓만 더한다.
   - 티켓은 PR 하나로 끝나는, 동작하는 단위다. 변경이 1,000줄(테스트 제외)을 넘을 것 같으면 나눈다.
   - Android 티켓은 iOS 짝 티켓에 의존한다.
   - 본문은 `.github/ISSUE_TEMPLATE/task.md`를 따른다. 수용 기준은 spec에 적고 티켓에는 완료 조건만 짧게 쓴다.
4. 등록 순서: 에픽을 먼저 만들고, 티켓을 만든 뒤 하위 이슈로 붙인다.
   ```bash
   gh issue create --title "<제목>" --label epic --body-file <파일>
   gh issue create --title "<제목>" --label ticket --label <플랫폼> --label <종류> --body-file <파일>
   gh api repos/yakmeogeotgae/app/issues/<에픽>/sub_issues -X POST -F sub_issue_id=<티켓의 id(번호 아님)>
   ```
   티켓의 id는 `gh api repos/yakmeogeotgae/app/issues/<번호> --jq .id`로 얻는다.
5. 의존(`의존: #번호`)은 실제 번호를 안 뒤에 본문을 고쳐 적는다.
6. 등록한 목록(번호, 제목, 의존)을 사람에게 알린다.
