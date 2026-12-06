# 리뷰

1. **낡은 문장을 찾는다.** 이 티켓이 바꾼 규칙, 이름, 경로를 `docs/`(병합한 spec, plan, 일지 제외), `.claude/`, `CLAUDE.md`, `ios/CLAUDE.md`, `android/CLAUDE.md`, 열린 티켓의 본문에서 검색해 맞추고 커밋한다. 검색한 말을 `.review/approval-2.md`에 적는다.
2. `scripts/check.sh`를 실행한다. 실패한 코드는 리뷰하지 않는다.
3. 커밋하지 않은 변경이 없는 상태에서 저장한다.
   ```bash
   mkdir -p .review
   git diff origin/main...HEAD > .review/diff.patch
   git rev-parse HEAD > .review/reviewed-head
   ```
4. **부를 리뷰어를 정한다** (`docs/guide/review.md`의 "리뷰어"):
   - diff에 `ios/`가 있으면 `ios-reviewer`, `android/`가 있으면 `android-reviewer`
   - 앱 코드가 바뀌었으면 `security-reviewer`
   - 화면이나 부품이 바뀌었으면 `design-reviewer`
5. **한 메시지에서 함께 부른다.** 넘기는 것은 경로뿐이다: `.review/diff.patch`, spec, plan, (디자인) `.review/shots/`. 구현하며 한 판단이나 대화 기록은 넘기지 않는다.
6. 응답을 고치지 않고 `.review/review-<리뷰어 이름>.md`에 저장한다.
   - 응답이 없거나 실패하면 한 번 다시 부른다. 또 실패하면 멈춘다.
   - `## 본 것`, `## 수용 기준`, `## 지적`이 빠졌으면 빠진 것을 알려 한 번 다시 부른다.

# 지적 처리와 승인 ②

## 지적 처리
`docs/guide/review.md`의 "반영 기준"을 따른다.

- P1, P2는 반영한다. 틀린 지적이면 반박 근거를 적는다(보안 P1은 반박하지 않는다).
- P3는 범위가 늘지 않으면 반영하고, 아니면 모음 티켓에 적는다. P4, P5는 처리하지 않는다.
- `확인 필요`는 코드를 확인해 근거가 생기면 지적처럼 처리한다. "보안"이나 "데이터 유실" 표시가 있으면 반드시 확인한다.
- 반영 뒤 `scripts/check.sh`를 다시 돌리고, 화면이 바뀌었으면 스크린샷을 다시 찍는다.
- 반영으로 코드가 바뀌었으면, 바뀐 부분만 그 리뷰어에게 추가 리뷰를 받는다.
  ```bash
  git diff <.review/reviewed-head의 커밋> HEAD > .review/diff-2.patch
  git rev-parse HEAD > .review/reviewed-head
  ```
  리뷰어에게 "추가 리뷰"와 `diff-2.patch`, spec, plan의 경로를 넘기고, 응답은 `.review/review-<리뷰어>-2.md`에 저장한다. 리뷰어마다 2번까지다.

## 승인 ②
`docs/guide/flow.md`의 "승인 ②의 기준"을 한 줄씩 대어 보고 `.review/approval-2.md`에 쓴다.

```markdown
# 승인 ② #번호

| 기준 | 결과 |
|---|---|
| scripts/check.sh | 통과 (마지막 실행 커밋) |
| P1, P2 | (리뷰어별 건수와 처리: 반영 커밋 또는 반박 근거) |
| 수용 기준 | (AC 번호별 리뷰어 판정) |
| 디자인 P1, P2 | |
| 보안 P1 | |
| 추가 리뷰 | (했으면 결과) |

## 처리하지 않은 지적
(P3 이하: 한 줄씩, 모음 티켓에 적은 것 표시)

## 낡은 문장 검색
(검색한 말과 맞춘 곳)

- 판정: 통과
```

- 하나라도 못 채우면 `- 판정: 보류`로 두고 고친다. 훅은 `- 판정: 통과`가 없으면 PR 생성과 병합을 막는다.
- 리뷰어가 `확인 못 함`이라고 한 수용 기준은, 테스트를 더하고 추가 리뷰로 `확인함`을 받아야 통과한다. 구현한 쪽이 스스로 "확인함"이라고 하지 않는다.
- 통과하면 [pr.md](pr.md)를 읽는다.
