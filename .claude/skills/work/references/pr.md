# 커밋 정리, 일지, PR, 병합

**`.review/approval-2.md`에 `- 판정: 통과`가 있을 때만** 한다.

## 묶는 기준
| 기준 | 내용 |
|---|---|
| 순서 | 문서 → 공유 파일 → 기능(의존하는 것부터) → 일지 |
| 단위 | 의미 있는 변경 하나. 보통 plan의 작업 하나 |
| 테스트 | 구현과 같은 커밋 |
| 리뷰 반영 | 원래 커밋에 합침 |
| 빌드 | 커밋마다 빌드가 되게 묶음 |

## 순서
1. **확인:** 지금 브랜치가 작업 브랜치이고, 커밋하지 않은 변경과 비밀 값이 없고, 아직 push하지 않았다.
2. **커밋 정리** (첫 push 전에만. 이미 계획과 같으면 건너뜀)
   ```bash
   git branch backup/<번호>-<요약>
   git merge-base origin/main HEAD          # 갈라진 지점을 읽는다
   git reset --soft <갈라진 지점>
   git reset -q                             # 계획대로 경로를 지정해 커밋한다
   git diff --quiet backup/<번호>-<요약> HEAD   # 종료 코드 0이어야 한다
   ```
   명령은 하나씩 실행한다. 같지 않으면 고칠 때까지 다음으로 가지 않는다.
3. **최신 main 반영:** `git fetch origin` 뒤 `git rebase origin/main`. 바뀐 것이 있으면 `scripts/check.sh`를 다시 실행한다.
4. **iOS 스크린샷 남기기 (iOS 화면 티켓만):** `.review/shots/ios-*.png`를 `docs/shots/ios/`로 복사해 커밋한다(`docs: #번호 iOS 스크린샷`). Android 티켓의 디자인 리뷰가 견준다.
5. **일지:** `journal` 스킬로 쓰고 커밋한다.
6. **push:** `git push -u origin <작업 브랜치>`
7. **PR 생성:** 아래 "PR 본문". `gh pr create --title ... --body-file ... --label <종류> --label <플랫폼> --assignee @me`. 라벨이 없으면 먼저 만든다.

## PR 본문
`.github/pull_request_template.md`를 채운다. 사람은 PR 본문으로 결과를 읽는다. 쉬운 말로 쓴다.
- **사용자가 보는 변화**: 무엇이 생겼는지 두세 줄
- **AI가 정한 것**: spec의 "AI가 정한 것"과 리뷰 반박 근거
- **리뷰 결과**: 리뷰어별 P1~P3 건수와 처리, 수용 기준 판정 표
- **스크린샷**: 화면 티켓이면 `docs/shots/` 또는 PR에 올린 이미지 (시안과 나란히)
- **버린 변경**: `.review/dropped.md`의 줄
- 체크리스트는 실제로 확인한 것만 체크한다.

## CI와 병합
1. `gh pr checks <번호> --watch --interval 30`으로 기다린다(최대 40분).
2. **실패하면:** `gh run view <run> --log-failed`에서 실패한 부분만 읽고 로컬에서 고친다. 새 커밋으로 push한다(history를 다시 쓰지 않는다). 코드가 바뀌었으면 바뀐 부분을 그 리뷰어에게 추가 리뷰받고 `.review/approval-2.md`를 갱신한다. 같은 실패가 3번이면 멈춘다.
3. **main이 앞서 가면:** `git fetch origin && git merge origin/main` 뒤 검사를 다시 돌리고 push한다.
4. **모두 통과하면:** `gh pr merge <번호> --squash --delete-branch`. `--admin`은 쓰지 않는다.
5. 병합을 확인한다: `gh pr view <번호> --json state,mergedAt`
6. 사람에게 알린다: PR 링크, 사용자가 보는 변화 한 줄, 다음 티켓 후보 한 줄.
7. 사람이 "끝까지 계속"이라고 했으면 `next` 스킬로 간다. 아니면 멈춘다.

## 문제가 생기면
| 상황 | 행동 |
|---|---|
| 충돌 | 해결하고 검사를 다시 실행. 일지만 충돌하면 양쪽 내용을 남김 |
| PR을 만든 뒤 코드가 바뀜 | 새 커밋. 바뀐 부분 추가 리뷰 |
| 브랜치 보호 때문에 병합이 거절됨 | 이유를 읽고 고침. 우회하지 않음 |
