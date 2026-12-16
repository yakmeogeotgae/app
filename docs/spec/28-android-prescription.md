# Spec: Android 처방 걸기와 수정

- 상태: 승인
- 티켓: #28
- 관련: `docs/spec/26-ios-prescription.md`(iOS 짝), `policy/prescription.md` RX-3·6·8·11·12·13·14·17·20·21, 화면 D5-Prescribe·D5-PrescribeToday·D6-RxEdit·Z2-RxPetDialogs

## 목표
Android의 처방 걸기와 수정이 iOS(#26)와 같은 모양과 동작을 갖는다.

## 범위
- 할 것: D5, D6, D2의 처방 줄·`다시 먹이기`·`다른 반려동물에게 걸기`, App-3의 `등록하고 반려동물에게 걸기`, 목 API
- 안 할 것: 첫 처방 뒤의 알림 권한 안내(알림 티켓), 오류 화면 다듬기(#39)
- 먼저 필요: #26, #27

## 수용 기준
| 번호 | 상황 | 결과 | 근거 |
|---|---|---|---|
| AC-1 | #26의 AC-1~AC-17을 Android에서 확인한다 | iOS와 결과가 같다. 화면, 뷰모델, 상태의 이름, 필드, 문구 키가 같다 | #26 spec, 14-components 12절 |
| AC-2 | 시각을 고른다 | 직접 그린 `TimeWheel`로 고른다. Material `TimePicker`와 `DatePicker`는 쓰지 않는다 | 티켓 #28 |
| AC-3 | D5, D6에서 시스템 뒤로 가기를 누른다 | 시트가 있으면 닫고, 없으면 앞 화면으로 돌아간다. 다이얼로그는 닫히지 않는다. 저장 중이면 화면은 그대로다 | 플랫폼 기본, #27 AC-3, `docs/spec/14-android-components.md` |

## 데이터와 API
#26의 `데이터와 API`를 Kotlin에서 같은 이름으로 둔다. `ApiError.PrescriptionAlreadyActive`를 더한다.

## AI가 정한 것
- #26의 "AI가 정한 것"을 그대로 따른다.
