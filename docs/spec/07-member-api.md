# Member API 명세

> 원본: `NIRVANA-Auth-Member-Payment-명세-2026-11-30-0947.xlsx`의 `Member API` 시트. 내용은 원본 그대로 옮겼고, 셀 색상 표시는 옮기지 않았다.

이메일 로그인 개정 요구사항 기준 · 구현 경로와 제안 계약 · 별도 표기가 없으면 필수 · 표의 경로 앞에 /api/v1이 붙는다(예: POST /api/v1/auth/login). /internal/\*\*은 Gateway에 라우트를 만들지 않는다(AUTH-101)

| 요구사항 ID | 기능 | HTTP 경로 · 연동 | 호출 주체 | 요청값 | 성공 응답 · 결과 | 상태 · 정책 | 실패 응답 (공통 코드 생략, '에러 코드' 시트 A 참고) |
|---|---|---|---|---|---|---|---|
| MEM-01,05 | 회원 프로필 생성 | 이벤트 · ProfileCreationRequested 소비 / ProfileCreated 발행 | Auth(Kafka) | eventId, userUuid, name, 선택 countryCode(없으면 null) | 프로필 생성(기본 닉네임 '순례자'+숫자 6자리) 후 ProfileCreated(eventId, userUuid) 발행 | 설계(11/28 변경). 기존 POST /internal/profiles 구현은 삭제(복구는 AUTH-19 ⑤ 이벤트 재발행이 담당). eventId·userUuid 기준 멱등. 이름 100자, 국가 코드 영문 2자. | 이벤트(응답 없음). eventId 중복은 무시 |
| MEM-02 | 내 프로필 조회 | GET /profiles/me | USER | 없음 | 200 · userUuid, name, nickname, countryCode(미선택이면 null) | 구현. Gateway 내부 토큰(X-Internal-Token)으로 사용자 확인(AUTH-36). 프로필이 아직 없으면(PENDING\_REGISTRATION) 404 → 화면은 '가입 처리 중' 표시. | PROFILE\_NOT\_FOUND 404 |
| MEM-03\~04 | 내 프로필 수정 | PUT /profiles/me | USER | name, nickname, 선택 countryCode | 200 · userUuid, name, nickname, countryCode(미선택이면 null) | 구현. 닉네임 중복 검사. 변경 대기기간 없음. 닉네임이 바뀌면 UserProfileUpdated 발행(MEM-39). 이름은 국가별 규칙(AUTH-96)으로 검증. | VALIDATION\_FAILED 400, PROFILE\_NOT\_FOUND 404, NICKNAME\_TAKEN 409 |
| MEM-04 | 닉네임 사용 가능 확인 | POST /profiles/nickname-availability | USER | nickname | 200 · available(boolean) | 구현. 닉네임 변경 화면용(가입 화면에서는 사용하지 않음). 저장 단계에서 중복 재검증. | VALIDATION\_FAILED 400 (중복이면 200 · available=false) |
| MEM-06 | 회원 프로필 익명화 | DELETE /internal/profiles/{userUuid} | Auth 서비스(서비스 서명 토큰, iss=auth-service) | 경로 userUuid | 204 | 구현. 처리 후 기존 닉네임 재사용 가능. | PROFILE\_NOT\_FOUND 404(Auth는 익명화 완료로 처리) |
| MEM-07 | 직원 목록 | GET /temple-staff/{templeUuid} | 해당 사찰 OWNER | 경로 templeUuid, 선택 쿼리 page, size | 200 · items\[{operatorUuid, templeUuid, role, createdAt}\], page, size, totalElements | 제안. | FORBIDDEN 403 |
| MEM-08 | 직원 상세 | GET /temple-staff/{templeUuid}/{operatorUuid} | 해당 사찰 OWNER | 경로 templeUuid, operatorUuid | 200 · operatorUuid, templeUuid, role, createdAt | 제안. | FORBIDDEN 403, STAFF\_NOT\_FOUND 404 |
| MEM-09\~12,17 | 직원 추가 | POST /temple-staff/{templeUuid} | 해당 사찰 OWNER | 경로 templeUuid, email, password, Idempotency-Key 헤더(제안) | 201 · operatorUuid, templeUuid, role=TRAINEE | 제안. Auth 계정과 Member 소속 모두 생성. 단일 소속 유지. | VALIDATION\_FAILED 400, FORBIDDEN 403, EMAIL\_ALREADY\_USED 409, STAFF\_ALREADY\_ASSIGNED 409 |
| MEM-13 | 직원 역할 변경 | PATCH /temple-staff/{templeUuid}/{operatorUuid}/role | 해당 사찰 OWNER | 경로 templeUuid, operatorUuid, role(MANAGER, STAFF, TRAINEE) | 200 · operatorUuid, templeUuid, role | 제안. OWNER 변경 제외. | VALIDATION\_FAILED 400(OWNER 지정 등), FORBIDDEN 403, STAFF\_NOT\_FOUND 404 |
| MEM-14\~18 | 직원 소속 해제 | DELETE /temple-staff/{templeUuid}/{operatorUuid} | 해당 사찰 OWNER | 경로 templeUuid, operatorUuid | 204 | 제안. Member 소속과 Auth 계정 삭제 후 접근 차단. 과거 업무 UUID 유지. | FORBIDDEN 403, STAFF\_NOT\_FOUND 404 |
| MEM-21 | 운영자 소속·역할 조회 | GET /internal/operators/{operatorUuid}/membership | Auth·Temple·Booking 서비스(서비스 서명 토큰) | 경로 operatorUuid | 200 · operatorUuid, templeUuid, role | 제안. 최신 소속 기준. 소속 없음 404 제안. | MEMBERSHIP\_NOT\_FOUND 404(소속 없음 → 호출한 서비스가 FORBIDDEN 403) |
| MEM-25 | 역할별 권한 조회 | GET /temple-staff/{templeUuid}/role-permissions | 해당 사찰 OWNER | 경로 templeUuid | 200 · items\[{role, permissions}\] | 제안. MANAGER, STAFF, TRAINEE를 반환. OWNER는 고정 인가. | FORBIDDEN 403 |
| MEM-26\~27 | 역할별 권한 변경 | PATCH /temple-staff/{templeUuid}/role-permissions/{role} | 해당 사찰 OWNER | 경로 templeUuid, role(MANAGER 또는 STAFF), permissions(정의된 boolean 속성 1개 이상) | 200 · role, permissions | 제안. TRAINEE 쓰기 금지. 조회 권한 조정 범위 미정. 보조 필드 설명 참조. | VALIDATION\_FAILED 400(TRAINEE 쓰기 권한 등), FORBIDDEN 403 |
| MEM-22,28\~32,37 | 업무 접근 인가 | POST /internal/operator-authorizations/check | Temple·Booking 서비스(서비스 서명 토큰) | operatorUuid, templeUuid, action. 직원 대상 작업에는 targetOperatorUuid | 200 · allowed, 선택 role 및 reason | 제안. 최신 소속·권한 사용. 설정 누락 시 거부. 고정 OWNER 기능은 역할로 검증. | 거부는 200 · allowed=false로 응답 |
| MEM-23\~24,34\~36 | 사찰 등록 연동 | 이벤트 · TempleUpserted | Temple | eventId, templeUuid, ownerOperatorUuid(이벤트 필드명 제안) | OWNER 소속과 3개 역할 권한 초기화 | 이벤트 설계. 중복 수신 시 중복 행 없이 복구. 기존 권한 변경값 보존. | 이벤트(응답 없음). eventId 중복은 무시 |
| MEM-26\~27 / DDL | permissions 필드 정의 | 요청·응답 스키마 | 역할 권한 | templeRead, programRead, programCreate, programUpdate, programStatusUpdate, scheduleRead, scheduleCreate, scheduleUpdate, scheduleStatusUpdate, bookingRead, bookingCancel, bookingAttendance | paymentRead, refundRead, reviewRead, reviewManage, stampRead, stampUpdate, noticeManage | 모든 속성 boolean. 목록은 02\_member.sql 기준. OWNER 전용 작업은 역할로 인가. | 해당 없음 |
| MEM-38 | 닉네임 조회(내부) | GET /internal/profiles/{userUuid}/nickname | Community 서비스(서비스 서명 토큰, iss=community-service) | 경로 userUuid | 200 · userUuid, nickname | 제안. 프로필 없음(가입 처리 중) 404. Community가 글·댓글 작성 시 사용. | PROFILE\_NOT\_FOUND 404(Community는 글 작성 거부) |
| MEM-39 | 닉네임 변경 이벤트 | 이벤트 · UserProfileUpdated 발행 | Member | eventId, userUuid, nickname, sourceVersion | Community가 작성자 표시명 갱신 | 설계. 닉네임 변경·탈퇴 익명화 시 발행. 개인정보는 nickname만. | 이벤트(발행) |
| MEM-40 | 즐겨찾기 등록 | POST /favorites | USER | targetType(TEMPLE 또는 PROGRAM), targetUuid | 201 · targetType, targetUuid, createdAt (이미 있으면 200) | 제안. 대상 존재 확인 후 저장. | VALIDATION\_FAILED 400, FAVORITE\_TARGET\_NOT\_FOUND 404 |
| MEM-41 | 즐겨찾기 해제 | DELETE /favorites/{targetType}/{targetUuid} | USER | 경로 targetType, targetUuid | 204 (이미 없어도 204) | 제안. | 없음(이미 없어도 204) |
| MEM-42 | 즐겨찾기 여부 조회 | GET /favorites/status | USER | 쿼리 targetType, targetUuids(최대 50개) | 200 · items\[{targetUuid, favorited}\] | 제안. 상세·목록 화면 하트 표시용. | VALIDATION\_FAILED 400(targetUuids 50개 초과 등) |
| MEM-43\~44 | 즐겨찾기 모아보기 | GET /favorites | USER | 쿼리 targetType(TEMPLE 또는 PROGRAM), page, size | 200 · items\[{targetType, targetUuid, createdAt}\], page, size, totalElements | 제안. 최근 추가순. 카드 내용은 카탈로그 조회 모델과 조합. 인기순·사찰별 수 제공 없음. | VALIDATION\_FAILED 400 |
