---
name: dispatch
description: "사람 없이 티켓을 병렬로 진행하는 지휘. 병합된 티켓을 정리하고, 의존이 끝난 티켓을 슬롯(iOS 2, Android 1, 두 앱 공통 1)에 나눠 워크트리마다 백그라운드 세션(claude --bg)으로 시작하고, 멈춘 세션을 살피고, 진행 상황을 일지에 남긴다. 사용자가 '병렬로 해', '알아서 다 해', '끝까지 계속', 'dispatch'라고 하거나 /loop가 부르면 사용한다. 한 티켓만 직접 하려면 next를 쓴다."
---

# 지휘 (병렬 진행)

메인 폴더의 대화가 지휘만 한다. 티켓의 개발은 하지 않는다. 티켓마다 워크트리 하나와 백그라운드 세션 하나가 `work` 스킬로 병합까지 한다(ADR-0013, `docs/guide/collaboration.md`의 "병렬 작업").

한 번 실행하면 아래를 한 바퀴 돈다. 사람 없이 계속 돌리려면 `/loop /dispatch`로 부른다.

## 슬롯
| 슬롯 | 티켓 | 기기 |
|---|---|---|
| ios-1, ios-2 | 라벨 `ios` | `scripts/devices.sh ios <1|2>`의 전용 시뮬레이터 |
| android-1 | 라벨 `android` | `scripts/devices.sh android 1`의 에뮬레이터 |
| both-1 | 라벨 `both`, 하네스와 모음 티켓 | 앱을 띄우지 않으면 기기 없음. 띄워야 하면 iOS·Android 슬롯이 빌 때만 시작 |

- 슬롯 수는 이 Mac(메모리 24GB)에 맞춘 값이다. 빌드가 메모리 부족으로 실패하면 ios-2를 쓰지 않는다.

## 한 바퀴
### 1. 맞추기
1. 메인 폴더가 `main`이고 커밋하지 않은 변경이 없는지 본다. 있으면 멈추고 알린다.
2. `git pull --ff-only origin main`, `git -C ../wiki pull --ff-only`

### 2. 끝난 일 정리
1. `claude agents --json --all --cwd <메인 폴더의 상위 폴더>`로 세션을 본다. 이름이 `ticket-<번호>`인 것이 티켓 세션이다.
2. 티켓의 PR이 병합됐으면: 세션을 `claude rm`으로 지우고, 워크트리(`../yakmeogeotgae-app-<번호>`)와 로컬 브랜치를 지운다. 커밋하지 않은 변경이 있으면 지우지 않고 일지에 적는다. `in-progress` 라벨을 뗀다.
3. 에픽의 하위 티켓이 모두 닫혔으면 에픽을 닫는다.

### 3. 멈춘 세션 살피기
세션이 끝났는데 PR이 병합되지 않은 티켓이 있으면 `claude logs ticket-<번호>`의 끝과 티켓의 댓글을 읽는다.

| 상황 | 행동 |
|---|---|
| `needs-human`을 달고 멈춤 | 그대로 둔다. 슬롯을 비운다 |
| 대화 한도, 오류, 중단으로 끝남 | 같은 워크트리에서 새 세션을 시작한다(아래 "다시 시작"). 같은 티켓이 3번 멈추면 `blocked` 라벨을 달고 슬롯을 비운다 |
| `work`가 "멈추는 경우"로 멈춤 (같은 실패 3번 등) | `blocked` 라벨을 달고 슬롯을 비운다 |
| PR의 CI가 기다림이나 실패로 남음 | 새 세션을 시작한다(아래 "다시 시작"). `work`가 PR 상태부터 이어서 한다 |

다시 시작:
- `claude --bg --resume`은 쓰지 않는다. 백그라운드에서 세션을 찾지 못하면 선택 화면에 멈춘다.
- 끝난 세션을 `claude rm ticket-<번호>`로 지운 뒤, 아래 5의 5번 명령으로 같은 이름(`--name ticket-<번호>`)의 새 세션을 시작한다. `work`가 워크트리의 `.review/`와 브랜치에서 단계를 알아 이어서 한다.
- 다시 시작할 때마다 일지에 `ticket-<번호> 다시 시작 (n번째, 이유)`를 한 줄 적는다. `claude rm`은 앞 세션의 기록을 지우므로, 멈춘 횟수는 일지의 이 줄로 센다.

### 4. 티켓 고르기
1. `gh issue list --label ticket --state open --json number,title,labels,body --limit 100`
2. `needs-human`, `blocked`, `in-progress` 라벨이 있는 티켓은 뺀다.
3. 본문의 `의존:`에 적힌 티켓이 모두 닫힌 것만 남긴다.
4. 모음 티켓의 항목이 5개 이상이면 both 슬롯에 먼저 넣는다.
5. 빈 슬롯마다, 라벨이 맞는 티켓 중 에픽 순서와 번호 순으로 첫 티켓을 고른다.
6. 같은 화면 폴더나 같은 공유 파일(목 데이터, 문구 파일, 경로 enum)을 크게 고칠 두 티켓은 동시에 시작하지 않는 것을 권장한다. 충돌은 늦게 병합하는 쪽이 `git merge origin/main`으로 푼다.

### 5. 시작
고른 티켓마다:
1. `gh issue edit <번호> --add-label in-progress --add-assignee @me`
2. 브랜치 이름을 `docs/project.md`의 규칙으로 정하고 워크트리를 만든다: `git worktree add ../yakmeogeotgae-app-<번호> -b <브랜치> origin/main`
3. 메인 폴더의 `.claude/settings.local.json`이 있으면 워크트리의 같은 곳에 복사한다.
4. 기기를 정한다: `scripts/devices.sh <ios|android> <슬롯 번호> > ../yakmeogeotgae-app-<번호>/.review/device.env` (`.review/`를 먼저 만든다). both 슬롯은 만들지 않는다.
5. 세션을 시작한다. 작업 폴더는 워크트리다.
   ```bash
   cd ../yakmeogeotgae-app-<번호> && claude --bg --permission-mode auto --name ticket-<번호> "/work #<번호>를 진행해. 병렬 세션이다. 기기는 .review/device.env를 쓴다. 병합까지 하고 끝나면 멈춰."
   ```
6. 일지에 시작한 티켓과 슬롯을 한 줄로 적는다.

### 6. 보고
진행 현황 이슈(제목 `docs: 진행 현황`, 고정됨)의 본문을 고친다. 사람은 이 이슈 하나로 전체 진행을 본다.

```markdown
마지막 갱신: YYYY-MM-DD HH:MM (KST)

## 진행 중
| 티켓 | 슬롯 | 단계 (spec, 개발, 리뷰, PR, CI) |

## 막힘
| 티켓 | 이유 | 필요한 것 |

## 최근 병합
| PR | 티켓 | 사용자가 보는 변화 |

## 에픽
| 에픽 | 닫힌 티켓 / 전체 |
```

단계는 워크트리의 파일로 안다: spec이 `승인`이면 개발, `.review/review-*.md`가 있으면 리뷰, PR이 있으면 PR·CI.
사람에게는 한 줄만 알린다: 병합 N, 진행 중 N(티켓 번호), 막힘 N(이유).

## 멈추는 경우
- 열린 티켓이 모두 `needs-human`이나 `blocked`이고 진행 중인 세션이 없음 → 남은 티켓과 이유를 알리고 `/loop`를 끝낸다.
- 메인 폴더에 남의 변경이 있음.
