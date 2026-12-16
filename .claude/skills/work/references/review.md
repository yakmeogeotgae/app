# 리뷰

1. **낡은 문장을 찾는다.** 이 티켓이 바꾼 규칙, 이름, 경로를 `docs/`(병합한 spec, plan, 일지 제외), `.claude/`, `CLAUDE.md`, `ios/CLAUDE.md`, `android/CLAUDE.md`, 열린 티켓의 본문에서 검색해 맞추고 커밋한다. 검색한 말을 `.review/approval-2.md`에 적는다.
2. 바뀐 앱의 `scripts/check.sh`를 실행한다. 실패한 코드는 리뷰하지 않는다.
3. 커밋하지 않은 변경이 없는 상태에서 저장한다.
   ```bash
   mkdir -p .review
   git diff origin/main...HEAD > .review/diff.patch
   git rev-parse HEAD > .review/reviewed-head
   ```
4. **바뀐 앱의 코드 리뷰어만 부른다** (`docs/guide/review.md`의 "리뷰어"). 앱이 안 바뀌었으면 부르지 않는다.
5. 넘기는 것은 경로뿐이다: `.review/diff.patch`, spec.
6. 응답을 고치지 않고 `.review/review-<리뷰어 이름>.md`에 저장한다.
   - 응답이 없거나 실패하면 한 번 다시 부른다. 또 실패하면 멈춘다.
   - `## 본 것`, `## 수용 기준`, `## 지적`이 빠졌으면 빠진 것을 알려 한 번 다시 부른다.

# 지적 처리와 승인 ②

## 지적 처리
`docs/guide/review.md`의 "반영 기준"을 따른다.

- P1, P2는 반영한다. 틀린 지적이면 반박 근거를 적는다(보안 P1은 반박하지 않는다).
- P3는 범위가 늘지 않으면 반영하고, 아니면 모음 티켓에 적는다. P4, P5는 처리하지 않는다.
- `확인 필요`는 코드를 확인해 근거가 생기면 지적처럼 처리한다. "보안"이나 "데이터 유실" 표시가 있으면 반드시 확인한다.
- 반영 뒤 `scripts/check.sh`를 다시 돌린다. 추가 리뷰는 부르지 않는다.

## 승인 ②
`docs/guide/flow.md`의 "승인 ②의 기준"을 채우면 `.review/approval-2.md`에 쓴다.

```markdown
# 승인 ② #번호
- check: 통과
- 리뷰: (P1, P2 건수와 처리. 남긴 것은 모음 티켓)

- 판정: 통과
```

통과하면 [pr.md](pr.md)를 읽는다.
