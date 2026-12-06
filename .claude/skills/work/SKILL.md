---
name: work
description: "티켓 하나를 문서 작성(승인 ①), TDD 개발, 스크린샷 비교, 분리한 리뷰, 승인 ②, 커밋 정리, PR, CI 확인, 병합까지 지휘하고 중단한 곳부터 이어서 한다. 사용자가 '이어서 해', '이 티켓 개발해', '리뷰 돌려', 'PR 만들자', '병합해'라고 하거나 next가 티켓을 시작하면 반드시 사용한다. 티켓 고르기는 next, 에픽과 티켓 나누기는 tickets를 쓴다."
---

# 티켓 작업 오케스트레이터

승인 ①②와 병합을 AI가 한다(ADR-0013). 기준은 `docs/guide/flow.md`에 있다. 기준을 못 채우면 통과시키지 않는다.

## 구성
| 참여자 | 맡는 일 | 부르는 방법 |
|---|---|---|
| 메인 대화 | 단계 판단, 문서, 구현, 스크린샷, 지적 처리, 승인, PR, 병합 | |
| `ios-reviewer`, `android-reviewer` | 플랫폼 코드 리뷰 | Agent 도구 `subagent_type` |
| `security-reviewer` | 보안 리뷰 | 같음 |
| `design-reviewer` | 스크린샷과 시안 비교 | 같음 |

- 리뷰 말고는 맡기지 않는다. 새 에이전트는 spec과 코드를 다시 읽어 느리고, 구현하며 알게 된 것이 끊긴다.
- 리뷰어 여럿은 서로 의존하지 않으니 한 메시지에서 함께 부른다.

## Workflow
1. **지금 단계를 판단한다.** 티켓은 지금 브랜치의 이름에서 안다. 지금 폴더가 티켓의 워크트리가 아니면 `next` 스킬로 간다. 위에서부터 처음 맞는 줄을 따른다.

   | 상태 | 갈 곳 |
   |---|---|
   | 이 브랜치의 PR이 병합됨 | `next` 스킬 |
   | 이 브랜치의 PR이 열려 있음 | [pr.md](references/pr.md)의 "CI와 병합" |
   | `.review/approval-2.md`에 `- 판정: 통과` | [pr.md](references/pr.md) |
   | 문서가 필요한데 spec이 `승인`이 아님 | [documents.md](references/documents.md) |
   | 구현이 남음 | [develop.md](references/develop.md) |
   | 구현이 끝났고 리뷰 파일이 없음 | [review.md](references/review.md)의 "리뷰" |
   | 리뷰 파일이 있음 | [review.md](references/review.md)의 "지적 처리와 승인 ②" |

   문서가 필요 없는 티켓은 `docs/guide/flow.md`의 "승인 ①을 건너뛰는 티켓"을 따른다.
2. **그 단계의 파일을 Read로 읽고 따른다.** 단계에 들어갈 때마다 다시 읽는다. 긴 대화에서는 앞에서 읽은 규칙이 흐려진다.
3. 조건을 채우면 다음 단계로 간다. 승인 ① 뒤에도 멈추지 않는다.

## 파일 전달
대화는 압축되므로 단계 사이의 결과는 파일로 넘긴다. `.review/`는 Git에 올리지 않는다.

| 파일 | 내용 |
|---|---|
| `.review/approval-1.md` | 승인 ①의 확인 결과 |
| `.review/diff.patch`, `diff-2.patch` | 리뷰할 변경 |
| `.review/reviewed-head` | 마지막 리뷰의 커밋 |
| `.review/shots/` | 스크린샷과 `README.md`(파일마다 화면 ID, 모드, 플랫폼) |
| `.review/review-<리뷰어>.md` | 리뷰어의 응답 그대로 |
| `.review/approval-2.md` | 승인 ②의 확인 결과와 판정 |
| `.review/dropped.md` | 버린 발견 (한 줄씩) |

## 병렬 세션
`dispatch`가 시작한 백그라운드 세션(이름 `ticket-<번호>`)이면:
- 사람에게 묻지 않는다. 사람은 보고 있지 않다. 결정은 문서에 남긴다.
- 기기는 `.review/device.env`의 것만 쓴다([develop.md](references/develop.md)의 "기기").
- 병합하면 `in-progress` 라벨을 떼고 세션을 끝낸다. 다음 티켓은 `dispatch`가 시작한다.
- 멈추면 티켓에 댓글로 이유를 남기고 `in-progress`를 `blocked`(또는 `needs-human`)로 바꾼 뒤 끝낸다.

## 멈추는 경우
아래에서만 멈추고, 티켓에 댓글로 상황을 남긴 뒤 사람에게 알린다.
- `docs/guide/collaboration.md`의 "사람에게 묻는 것"이 필요함 → `needs-human` 라벨을 단다. 외부 키가 없는 것은 멈출 이유가 아니다(`docs/credentials.md`의 임시 값)
- 같은 실패를 3번 고쳐도 해결 안 됨
- 리뷰어를 부를 수 없음 (직접 리뷰로 대신하지 않는다)
- 추가 리뷰 3번째에도 P1
- 커밋하지 않은 남의 변경이 있음

작업을 끝내지 못하고 대화를 마치면 `journal` 스킬로 일지를 남긴다.
