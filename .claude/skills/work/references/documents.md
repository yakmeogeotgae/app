# 문서 작성과 승인 ①

`docs/guide/documents.md`의 "spec", "plan"과 `.claude/rules/doc-style.md`를 Read로 읽는다. 이미 이 대화에 있으면 다시 읽지 않는다.

1. **읽는다.** 티켓 본문, `docs/05-prompts.md`의 해당 단계, `docs/04-native-spec.md`의 관련 절, 위키 정책서(`../wiki/policy/`)의 관련 정책, 관련 화면 PNG(`design/screens/`, `dark/`), `design/10-exceptions-and-copy.md`의 관련 절, `design/14-components.md`의 관련 부품. Android 티켓이면 iOS 짝 티켓의 spec, plan, 병합된 코드.
   - 화면 PNG는 Read로 열어 직접 본다. 파일 이름만 보고 적지 않는다.
   - 위키의 `status: 확정`이 아닌 문서는 근거로 쓰지 않는다.
2. **어긋남을 찾는다.** 위키와 명세, 명세와 디자인, 디자인과 문구 문서가 다른 곳을 찾는다. 위키를 따르고, 디자인끼리 다르면 `10-exceptions-and-copy.md`(문구)와 PNG(모양)를 따른다. 어긋남은 모음 티켓에 한 줄씩 적는다.
3. **초안을 쓴다:** spec → plan. ADR이나 아키텍처가 바뀌면 먼저 그것을 고친다. 기술이나 패턴을 새로 고르면 국내 기업 기술 블로그와 공식 문서를 WebSearch로 찾아 ADR에 근거와 링크를 적는다.
   - 수용 기준은 사람이 보는 동작으로 쓰고, 근거 칸에 정책 ID, 화면 ID, 문구 절을 적는다.
   - 화면 티켓은 비교할 화면 ID와 모드(화이트, 다크, 큰 글자)를 `[화면]` 기준으로 적는다.
   - 모든 수용 기준을 plan의 "검증할 내용"에 넣는다.
4. **승인 ①을 스스로 확인한다.** `docs/guide/flow.md`의 "승인 ①의 기준"을 한 줄씩 대어 보고 결과를 `.review/approval-1.md`에 쓴다.
   ```markdown
   # 승인 ① #번호

   | 기준 | 결과 |
   |---|---|
   | 수용 기준마다 근거 | (AC 번호: 근거) |
   | 기획에 없는 요구 없음 | |
   | 위키와 명세의 어긋남 | (찾은 것, 따른 것) |
   | 수용 기준이 모두 plan에 | |
   | 정하지 않은 것 | (없음 또는 AI가 정한 것) |
   | iOS 짝과 번호 일치 | (Android만) |

   - 판정: 통과
   ```
   하나라도 못 채우면 고치고 다시 확인한다.
5. **통과하면** spec과 plan의 상태를 `승인`으로 바꾸고, 문서만 경로를 지정해 로컬 커밋한다(`docs: #번호 spec과 plan`). 그다음 멈추지 않고 [develop.md](develop.md)를 읽는다.
