# Spec: Android 약 목록, 등록, 상세

- 상태: 승인
- 티켓: #27
- 관련: `docs/spec/25-ios-medication.md`(iOS 짝), `policy/prescription.md` RX-10·15·16·18·19·22, `design/10-exceptions-and-copy.md` 4절·7절·8절, 화면 D1-MedList·App-3-AddMedication·D2-MedDetail

## 목표
Android의 약 탭이 iOS의 약 탭(#25)과 같은 모양과 동작을 갖는다.

## 범위
- 할 것: 약 탭의 목록(D1), 약 등록과 수정(App-3), 상세(D2), 삭제, 목 API의 약 등록·수정
- 안 할 것: 처방 걸기·수정·다시 먹이기(#28), 403·404 밖의 오류 화면 다듬기(#39)

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | #25의 AC-1~AC-16, AC-18, AC-19를 Android에서 확인한다 | iOS와 결과가 같다. 화면, 뷰모델, 상태의 이름과 문구 키가 같다 | #25 spec, 14-components 12절 |
| AC-2 | 입력 화면에서 키보드가 뜬다 | 입력 칸과 버튼이 키보드를 피한다 | #25 AC-17 |
| AC-3 | 상세, 등록, 수정 화면에서 시스템 뒤로 가기를 누른다 | 앞 화면으로 돌아간다. 저장 중인 등록·수정 화면은 그대로다 | 플랫폼 기본, iOS `close` |

## 데이터와 API
`ApiClient`에 `createMedication(familyId, name, unit, memo)`, `updateMedication(medicationId, name, unit, memo)`를 더한다. 같은 이름은 `ApiError.MedicationNameDuplicated`다. 목 시드의 심장약에 메모를, 보리에게 끝난 심장약 처방을 더한다(iOS `MockData`와 같다).

## AI가 정한 것
- #25의 "AI가 정한 것"을 그대로 따른다.
- 처방 화면은 #28이라 `다시 먹이기`, `다른 반려동물에게 걸기`, 처방 줄은 눌러도 아무것도 하지 않는다. `등록하고 반려동물에게 걸기`는 새 약의 상세를 연다.
