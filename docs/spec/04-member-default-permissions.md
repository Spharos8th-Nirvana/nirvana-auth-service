# Member 기본 권한

> 원본: `NIRVANA-Auth-Member-Payment-명세-2026-11-30-0947.xlsx`의 `Member 기본 권한` 시트. 내용은 원본 그대로 옮겼고, 셀 색상 표시는 옮기지 않았다.

| 권한 컬럼 | 설명 | MANAGER | STAFF | TRAINEE |
|---|---|---|---|---|
| templeRead | 사찰 정보 조회 | TRUE | TRUE | TRUE |
| programRead | 프로그램 조회 | TRUE | TRUE | TRUE |
| programCreate | 프로그램 등록 | TRUE | FALSE | FALSE |
| programUpdate | 프로그램 수정 | TRUE | FALSE | FALSE |
| programStatusUpdate | 프로그램 상태 변경 | TRUE | FALSE | FALSE |
| scheduleRead | 회차 조회 | TRUE | TRUE | TRUE |
| scheduleCreate | 회차 등록 | TRUE | FALSE | FALSE |
| scheduleUpdate | 회차 수정 | TRUE | FALSE | FALSE |
| scheduleStatusUpdate | 회차 상태 변경 | TRUE | FALSE | FALSE |
| bookingRead | 예약 조회 | TRUE | TRUE | TRUE |
| bookingCancel | 사찰 측 예약 취소(BK-25) | TRUE | TRUE | FALSE |
| bookingAttendance | 이용완료·노쇼 처리(BK-27·28) | TRUE | TRUE | FALSE |
| paymentRead | 결제 조회 | TRUE | TRUE | FALSE |
| refundRead | 환불 조회 | TRUE | FALSE | FALSE |
| reviewRead | 후기 조회 | TRUE | TRUE | TRUE |
| reviewManage | 후기 관리 | TRUE | FALSE | FALSE |
| stampRead | 스탬프 조회 | TRUE | TRUE | TRUE |
| stampUpdate | 스탬프 수정 | TRUE | TRUE | FALSE |
| noticeManage | 사찰 공지·고정·탭 관리 | TRUE | FALSE | FALSE |

출처: 요구사항 모음 11/24판 Member 4.2. OWNER는 이 표에 없고 역할로 인가한다(MEM-31). TRAINEE 쓰기 권한은 항상 FALSE이며 바꿀 수 없다(MEM-26).
