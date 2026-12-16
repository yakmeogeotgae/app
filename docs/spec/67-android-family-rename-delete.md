# Spec: Android 가족 이름 바꾸기, 가족 삭제

- 상태: 승인
- 티켓: #67
- 관련: `policy/family.md` FAM-9·10·16·19, `design/10-exceptions-and-copy.md` 2절·7절, 화면 App-5-Family·Z3-FamilyDialogs·B4-FamilyName, 백엔드 `docs/spec/64-family-rename-delete.md`, 짝 티켓 `docs/spec/65-ios-family-rename-delete.md`

## 목표
가족장이 가족 탭의 `더 보기`에서 가족 이름을 바꾸고 가족을 삭제한다. 동작과 문구는 iOS(#65)와 같다.

## 범위
- 할 것: 가족 이름 바꾸기 화면, 가족 삭제 다이얼로그 둘, `:core:data`의 API와 목
- 안 할 것: 다른 구성원이 바꾼 이름을 푸시로 바로 반영하기
- 먼저 필요: #35, #65

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1~AC-9 | #65의 AC-1~AC-9의 상황 | #65의 AC-1~AC-9의 결과와 같다 | #65 spec |
| AC-10 | 이름 바꾸기 화면에서 시스템 뒤로 가기를 한다 | 가족 탭으로 돌아간다 | 플랫폼 기본 |
| AC-11 | 저장이나 삭제 요청 중에 그 화면을 떠난다 | 요청은 끝까지 간다. 늦은 결과는 다른 화면이나 다른 가족의 화면을 닫지 않는다 | #65 "저장 요청은 멈추지 않는다", `.claude/rules/android.md` 화면 닫기 |
| AC-12 | [화면] 가족 이름 바꾸기, Z3의 삭제 두 장을 화이트·다크·큰 글자로 본다 | #65 AC-10과 같다 | 화면 ID |

## 데이터와 API
| 함수 | 결과 | 오류 | 백엔드 |
|---|---|---|---|
| `renameFamily(familyId, name)` | `Family` | 400, 403, 404, 5xx | spec 64 AC-1~AC-4 |
| `deleteFamily(familyId)` | 없음 | 403, 404, 409, 5xx | spec 64 AC-3~AC-6 |

## AI가 정한 것
- #65의 "AI가 정한 것"을 그대로 따른다.
- 요청은 화면보다 오래 사는 `FamilyRequestGate`에서 보낸다.
- 디버그 인텐트 값: `yakScreen familyRename`, `yakDialog deleteFamily`(`yakScreen familyNew`와 함께면 혼자일 때의 다이얼로그).
