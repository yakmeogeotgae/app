---
name: next
description: "다음 티켓을 골라 시작하거나 하던 티켓을 이어서 한다. 병합된 티켓을 정리하고, 의존이 끝난 티켓 중 순서가 가장 빠른 것을 골라 담당 지정, 워크트리 생성, work 스킬로 넘긴다. 사용자가 '다음', '다음 작업', '다음 티켓', '계속해', '끝까지 계속', '12번 해', 'next'라고 하면 사용한다. 에픽과 티켓을 새로 만드는 일은 tickets를 쓴다."
argument-hint: "[티켓 번호]"
---

# 다음 작업

티켓 번호: $ARGUMENTS (비어 있으면 AI가 고른다)

사람은 티켓을 고르지 않는다. AI가 고르고, 고른 이유를 한 줄로 알린다(ADR-0013).

여러 티켓을 사람 없이 병렬로 진행하려면 이 스킬이 아니라 `dispatch` 스킬을 쓴다. 이 스킬은 지금 대화에서 티켓 하나를 직접 한다.

## Workflow
### 1. 기본 브랜치 맞추기
메인 폴더의 대화만 한다. `git rev-parse --git-dir`와 `git rev-parse --git-common-dir`가 다르면 워크트리이니 3으로 간다.

1. `git status --porcelain`이 비어 있지 않으면 알리고 멈춘다. 지우지 않는다.
2. `git switch main`, `git pull --ff-only origin main`
3. `git -C ../wiki pull --ff-only` (실패해도 계속하고 알린다)

### 2. 병합된 티켓 정리
1. `gh pr list --state merged --limit 20 --json number,headRefName,closingIssuesReferences`로 최근 병합된 PR을 본다.
2. 그 PR의 워크트리(`../yakmeogeotgae-app-<번호>`)가 남아 있으면 `git worktree remove`로 지우고, 로컬 브랜치와 원격 작업 브랜치를 지운다. 커밋하지 않은 변경이 있는 워크트리는 지우지 않고 알린다.
3. 에픽의 하위 티켓이 모두 닫혔으면 에픽을 닫는다.

### 3. 하던 티켓
- 지금 폴더가 티켓의 워크트리이면 `work` 스킬로 이어서 한다.
- 열린 PR이 있는 내 티켓(`gh pr list --author @me --state open`)이 있으면 그 PR의 CI와 병합부터 끝낸다. `work` 스킬의 [pr.md](../work/references/pr.md)의 "CI와 병합"으로 간다.
- 워크트리는 있는데 PR이 없는 티켓이 있으면 그 워크트리로 들어가 `work` 스킬로 이어서 한다.

### 4. 티켓 고르기
번호를 받았으면 그 티켓이다. 아니면:
1. `gh issue list --label ticket --state open --json number,title,labels,body --limit 100`
2. `needs-human`, `blocked`, `in-progress` 라벨이 있는 티켓은 뺀다.
3. 본문의 `의존:`에 적힌 티켓이 모두 닫힌 것만 남긴다.
4. 모음 티켓의 항목이 5개 이상이면 그것을 고른다.
5. 남은 것 중 에픽 순서, 그 안에서 iOS → Android, 번호 순으로 첫 티켓을 고른다.
6. 고를 티켓이 없으면 남은 티켓과 막힌 이유(의존, `needs-human`)를 알리고 멈춘다.

### 5. 시작
1. `gh issue edit <번호> --add-assignee @me --add-label in-progress`
2. 브랜치 이름을 `docs/project.md`의 규칙으로 정한다. 종류는 티켓 제목의 종류다.
3. `git worktree add ../yakmeogeotgae-app-<번호> -b <브랜치> origin/main`
4. `EnterWorktree`로 들어간다. 못 들어가면 경로를 알리고 멈춘다.
5. "#번호 제목을 시작해요. (고른 이유 한 줄)"을 알리고 `work` 스킬을 따른다.

## 끝까지 계속
사람이 "끝까지 계속"이나 "알아서 다 해"라고 하면 `dispatch` 스킬을 `/loop /dispatch`로 돌린다.
