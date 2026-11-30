# 에러 코드 (Auth·Member·Gateway)

> 원본: `NIRVANA-Auth-Member-Payment-명세-2026-11-30-0947.xlsx`의 `에러 코드` 시트. 내용은 원본 그대로 옮겼고, 셀 색상 표시는 옮기지 않았다.

응답 형식은 팀 컨벤션(nirvana-conventions 07-api 7.2)의 공통 Wrapper ApiResponse&lt;T&gt;를 따른다. 성공: {success: true, data, error: null}. 실패: {success: false, data: null, error: {code, message, traceId}}. 필드 검증 실패(VALIDATION\_FAILED)만 error.details\[{field, reason}\]를 추가한다. traceId는 구할 수 없으면 null, 204·파일 응답은 Wrapper 없음. 공통 코드(A)는 community·media 서비스와 같은 이름을 쓴다. 외부 = 프론트가 받는 응답, 내부 = 서비스끼리 주고받는 응답. 맨 아래 F는 기존 코드에서 바꿀 것 목록

## A. 공통 — Gateway가 응답하거나 모든 서비스에서 같은 의미로 쓰는 코드

| 구분 | code | HTTP | 응답하는 곳 | 받아서 처리하는 곳 | 요청 흐름 | 발생 API | 상황(언제 나는지) | 받는 쪽 처리 | 근거 |
|---|---|---|---|---|---|---|---|---|---|
| 외부 | VALIDATION\_FAILED | 400 | 각 서비스(Auth·Member) | Frontend | Frontend → Gateway → 각 서비스 | 입력값이 있는 모든 API | 필수값 누락, 형식 오류(이메일, 국내 휴대전화 번호(01X로 시작 10\~11자리), 비밀번호 8\~64자·3종류·72바이트, 국가별 이름 규칙, 닉네임 30자 등), 비밀번호 확인 불일치. error.details\[{field, reason}\]에 틀린 칸이 모두 담김 | 각 입력칸 아래에 reason 표시 후 다시 제출 | AUTH-14·15·95·96, MEM-03 |
| 외부 | INVALID\_REQUEST | 400 | 각 서비스(Auth·Member) | Frontend | Frontend → Gateway → 각 서비스 | 본문·파라미터가 있는 모든 API | JSON 본문을 읽을 수 없음, 파라미터 타입 불일치, 위 표에 없는 4xx(406·413·415 등은 상태코드만 유지하고 이 코드 사용) | 요청 형식 오류로 보고 수정(개발 단계 버그) | 컨벤션 05 |
| 외부 | UNAUTHORIZED | 401 | Gateway(재발급·로그아웃은 Auth) | Frontend | Frontend → Gateway | 로그인이 필요한 모든 API, POST /auth/token/refresh, POST /auth/logout | Authorization 헤더 없음·형식 오류·서명 불일치·만료, 로그아웃이나 비밀번호 변경으로 폐기된 세션(sid), 정지·삭제로 차단된 계정. 재발급은 refreshToken 없음·만료·재사용 감지·최초 로그인 30일 초과 | 재발급 1회 → 성공하면 원래 요청 1회 재시도. 재발급·로그인·로그아웃 API의 401이면 재시도 없이 로그인 화면 | AUTH-35·37·39·98 |
| 외부 | FORBIDDEN | 403 | 각 서비스 | Frontend | Frontend → Gateway → 각 서비스 | 권한을 확인하는 API | 로그인은 했지만 계정 유형(USER/OPERATOR/ADMIN)이 맞지 않음, 다른 사찰 데이터·OWNER 전용 기능 접근, 소셜 전용 계정의 비밀번호 변경 | 권한 없음 안내. 재발급하지 않음 | AUTH-33·34·74, MEM-22·29 |
| 외부 | CSRF\_INVALID | 403 | Gateway | Frontend | Frontend → Gateway | - | 삭제(결정 31). 쿠키로 인증하지 않아 CSRF 검사를 하지 않으므로 쓰지 않는다. | - | AUTH-97 |
| 외부 | ACCOUNT\_WITHDRAWAL\_PENDING | 403 | Gateway | Frontend | Frontend → Gateway | 로그인·로그아웃·재발급·내 계정 조회·탈퇴 취소를 뺀 보호 API | 탈퇴 신청 후 7일 유예 중인 계정이 예약·프로필 수정 등 다른 기능을 호출 | 탈퇴 취소 화면으로 이동 | AUTH-76·77 |
| 외부 | NOT\_FOUND | 404 | Gateway 또는 각 서비스 | Frontend | Frontend → Gateway (→ 각 서비스) | 없는 주소, /internal/\*\* | 요청한 주소가 없음, 외부에서 /internal/\*\* 호출(Gateway가 막음). 없는 데이터는 이 코드 대신 도메인 코드(PROFILE\_NOT\_FOUND 등)를 씀 | 잘못된 주소로 보고 수정(개발 단계 버그) | AUTH-36, 컨벤션 05 |
| 외부 | METHOD\_NOT\_ALLOWED | 405 | 각 서비스 | Frontend | Frontend → Gateway → 각 서비스 | 모든 API | 주소는 맞지만 허용하지 않는 HTTP 메서드 | 잘못된 호출로 보고 수정(개발 단계 버그) | 컨벤션 05 |
| 외부 | RATE\_LIMITED | 429 | Gateway | Frontend | Frontend → Gateway | 모든 API(특히 로그인) | 같은 IP에서 짧은 시간에 요청이 너무 많음(임계값 별도 결정) | 잠시 후 다시 시도 안내. 자동 재시도하지 않음 | AUTH-28 |
| 외부 | SERVICE\_UNAVAILABLE | 503 | Gateway | Frontend | Frontend → Gateway → (Eureka) 각 서비스 | 모든 API | 대상 서비스 인스턴스가 Eureka에 없음·전부 다운, Redis 장애로 토큰 폐기 여부를 확인할 수 없음(통과시키지 않음) | 일시 오류 안내. 조회 요청만 몇 초 뒤 1회 재시도 | AUTH-35 |
| 외부 | GATEWAY\_TIMEOUT | 504 | Gateway | Frontend | Frontend → Gateway → 각 서비스 | 모든 API | 서비스가 제한 시간 안에 응답하지 않음 | 상태를 바꾸는 요청은 자동 재시도하지 말고 결과를 다시 조회 | - |
| 외부 | INTERNAL\_SERVER\_ERROR | 500 | 각 서비스 | Frontend | Frontend → Gateway → 각 서비스 | 모든 API | 예상하지 못한 서버 오류 | 일시 오류 안내 | - |

## B. Frontend ↔ Auth — 가입·로그인·계정

| 구분 | code | HTTP | 응답하는 곳 | 받아서 처리하는 곳 | 요청 흐름 | 발생 API | 상황(언제 나는지) | 받는 쪽 처리 | 근거 |
|---|---|---|---|---|---|---|---|---|---|
| 외부 | EMAIL\_ALREADY\_USED | 409 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/signup/email-verification/send, POST /auth/signup | 이미 일반 회원으로 가입된 이메일(탈퇴 완료 전 포함). 발송 단계에서 먼저 걸러지고, 가입 제출 때 한 번 더 확인(동시 가입은 DB UNIQUE가 막음) | '이미 가입된 이메일' 안내 + 로그인 화면 링크 | AUTH-04·05 |
| 외부 | EMAIL\_ALREADY\_USED | 409 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/signup/social | 소셜 가입에 쓸 이메일을 다른 계정이 이미 사용 중 | 기존 계정으로 로그인한 뒤 내 정보에서 소셜 계정을 연결하라고 안내(자동 연결 없음) | AUTH-94 |
| 외부 | EMAIL\_ALREADY\_USED | 409 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/me/email-verification/send, PATCH /auth/me/email | 바꾸려는 이메일을 다른 계정이 사용 중 | 다른 이메일 입력 안내 | AUTH-72 |
| 외부 | EMAIL\_ALREADY\_USED | 409 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/operators/signup | 운영자 계정 중에 같은 이메일이 있음 | 다른 이메일 입력 안내 | AUTH-59 |
| 외부 | EMAIL\_RESEND\_TOO\_SOON | 429 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/signup/email-verification/send, POST /auth/me/email-verification/send, POST /auth/password-reset/email-verification/send | 마지막 발송 후 1분이 지나지 않음 | 남은 시간 표시, 버튼 비활성 | AUTH-09 |
| 외부 | EMAIL\_DELIVERY\_FAILED | 503 | Auth | Frontend | Frontend → Gateway → Auth → (메일 발송) | POST /auth/signup/email-verification/send, POST /auth/me/email-verification/send, POST /auth/password-reset/email-verification/send | 메일 발송 요청이 실패함 | 잠시 후 다시 받기 안내 | AUTH-09 |
| 외부 | INVALID\_EMAIL\_VERIFICATION\_CODE | 400 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/signup/email-verification/verify, POST /auth/me/email-verification/verify, POST /auth/password-reset/email-verification/verify | 번호가 틀림, 발급 후 5분 지남, 5번째 오입력부터. 5회 실패 후에는 맞는 번호를 넣어도 실패(같은 코드, 11/27 결정) | 다시 입력. 5회 실패 후에는 새 번호 받기 안내 | AUTH-11·12 |
| 외부 | INVALID\_EMAIL\_VERIFICATION\_TOKEN | 400 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/signup, POST /auth/signup/social, PATCH /auth/me/email, POST /auth/password/reset(resetToken) | 인증 성공 후 30분이 지남, 이미 사용한 증빙, 증빙의 이메일과 제출한 이메일이 다름 | 이메일 인증 단계로 되돌림 | AUTH-12·13 |
| 외부 | INVALID\_CREDENTIALS | 401 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/login, /auth/operators/login, /auth/admins/login | 이메일이 없거나 비밀번호가 틀림(둘을 구분하지 않음), 소셜 전용 계정에 비밀번호로 로그인 | 같은 문구로 안내. 재발급 시도하지 않음 | AUTH-26·98 |
| 외부 | LOGIN\_LOCKED | 429 | Auth | Frontend | Frontend → Gateway → Auth | 로그인 3종 | 같은 계정이 5회 연속 실패해 5분간 제한 중 | 5분 뒤 다시 시도 안내 | AUTH-27\~29 |
| 외부 | ACCOUNT\_SUSPENDED | 403 | Auth | Frontend | Frontend → Gateway → Auth | 로그인 3종, GET /auth/social/{provider}/callback | INACTIVE·SUSPENDED 계정 | 이용 제한 안내 | AUTH-25 |
| 외부 | ACCOUNT\_PENDING\_APPROVAL | 403 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/operators/login | 수동 심사 중인 운영자(PENDING\_APPROVAL) | 심사 대기 안내 | AUTH-62 |
| 외부 | BUSINESS\_VERIFICATION\_FAILED | 400 | Auth | Frontend | Frontend → Gateway → Auth → Temple(사업자 검증) | POST /auth/operators/signup | 외부 API 결과 사업자 정보가 일치하지 않음(API 장애·고유번호 단체는 202 수동 심사로 넘어감) | 사업자 정보 다시 입력 | AUTH-60·61 |
| 외부 | SOCIAL\_AUTH\_FAILED | 400 | Auth | Frontend | Frontend → Gateway → Auth → 소셜 제공자 | GET /auth/social/{provider}/authorize, /callback, POST /auth/reauth(소셜), 소셜 연결 | 지원하지 않는 provider, state 불일치·만료, 제공자 오류, 사용자가 동의 화면에서 취소 | 소셜 로그인 다시 시도 안내 | AUTH-44\~47 |
| 외부 | INVALID\_SOCIAL\_SIGNUP\_TOKEN | 400 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/signup/social | 콜백에서 받은 소셜 가입 토큰이 만료되었거나 위조됨 | 소셜 로그인부터 다시 | AUTH-48 |
| 외부 | PASSWORD\_MISMATCH | 400 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/reauth, PUT /auth/me/password | 로그인한 상태에서 현재 비밀번호가 틀림(401이 아니라서 재발급을 일으키지 않음) | 현재 비밀번호 칸에 오류 표시 | AUTH-50·74 |
| 외부 | INVALID\_REAUTH\_TOKEN | 400 | Auth | Frontend | Frontend → Gateway → Auth | POST·DELETE /auth/me/social-accounts/{provider} | 재인증 토큰이 만료되었거나 다른 목적으로 발급됨 | 재인증부터 다시 | AUTH-50·58 |
| 외부 | SOCIAL\_ACCOUNT\_ALREADY\_LINKED | 409 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/me/social-accounts/{provider} | 그 제공자 계정이 다른 회원에 연결되어 있음, 또는 같은 제공자를 이미 연결함 | 연결 불가 안내 | AUTH-49 |
| 외부 | LAST\_LOGIN\_METHOD | 409 | Auth | Frontend | Frontend → Gateway → Auth | DELETE /auth/me/social-accounts/{provider} | 해제하면 남는 로그인 수단이 없음 | 다른 로그인 수단을 먼저 연결하라고 안내 | AUTH-58 |
| 외부 | OPERATOR\_NOT\_FOUND | 404 | Auth | Frontend(OWNER) | Frontend → Gateway → Auth | PUT /auth/operators/staff/{operatorUuid}/password | 비밀번호를 바꿀 직원 계정이 없음(이미 삭제됨) | 직원 목록을 다시 조회 | AUTH-70 |
| 외부 | INVALID\_ACCOUNT\_STATUS | 409 | Auth | Frontend | Frontend → Gateway → Auth | POST /auth/me/withdrawal, DELETE /auth/me/withdrawal | 이미 탈퇴 신청한 상태에서 다시 신청, 탈퇴 유예 중이 아닌데 취소, 유예가 끝나 탈퇴 완료됨 | 내 계정을 다시 조회해 현재 상태 표시 | AUTH-75\~78 |

## C. Frontend ↔ Member — 프로필·직원·즐겨찾기

| 구분 | code | HTTP | 응답하는 곳 | 받아서 처리하는 곳 | 요청 흐름 | 발생 API | 상황(언제 나는지) | 받는 쪽 처리 | 근거 |
|---|---|---|---|---|---|---|---|---|---|
| 외부 | PROFILE\_NOT\_FOUND | 404 | Member | Frontend | Frontend → Gateway → Member | GET·PUT /profiles/me | 가입 직후 프로필 생성 이벤트가 아직 처리되지 않음(계정 상태 PENDING\_REGISTRATION) | '가입 처리 중' 표시, 몇 초 뒤 다시 조회 | MEM-02, AUTH-25 |
| 외부 | NICKNAME\_TAKEN | 409 | Member | Frontend | Frontend → Gateway → Member | PUT /profiles/me | 저장 시점에 다른 회원이 같은 닉네임을 사용 중(중복 확인 뒤 다른 사람이 먼저 바꾼 경우 포함) | 닉네임 칸에 오류 표시 | MEM-04 |
| 외부 | EMAIL\_ALREADY\_USED | 409 | Member(Auth 응답을 그대로 전달) | Frontend(OWNER) | Frontend → Gateway → Member → Auth | POST /temple-staff/{templeUuid} | 직원 이메일이 이미 운영자 계정에 있음(Auth가 409 → Member가 같은 코드로 응답) | 다른 이메일 입력 안내 | MEM-09, AUTH-66 |
| 외부 | STAFF\_NOT\_FOUND | 404 | Member | Frontend(OWNER) | Frontend → Gateway → Member | GET·PATCH·DELETE /temple-staff/{templeUuid}/{operatorUuid} | 그 사찰에 해당 직원이 없음(이미 해제됨, 다른 사찰 직원) | 직원 목록을 다시 조회 | MEM-13\~15 |
| 외부 | STAFF\_ALREADY\_ASSIGNED | 409 | Member | Frontend(OWNER) | Frontend → Gateway → Member | POST /temple-staff/{templeUuid} | 이미 다른 사찰에 소속된 운영자 | 소속 중복 안내 | MEM-12 |
| 외부 | FAVORITE\_TARGET\_NOT\_FOUND | 404 | Member | Frontend | Frontend → Gateway → Member → (카탈로그 조회) | POST /favorites | 없는 사찰·프로그램 UUID | 대상 없음 안내 후 화면 갱신 | MEM-40 |

## D. 서비스 간 내부 호출 — 프론트는 직접 보지 않음

| 구분 | code | HTTP | 응답하는 곳 | 받아서 처리하는 곳 | 요청 흐름 | 발생 API | 상황(언제 나는지) | 받는 쪽 처리 | 근거 |
|---|---|---|---|---|---|---|---|---|---|
| 내부 | INVALID\_INTERNAL\_TOKEN | 401 | 각 서비스 | Gateway 로그·운영 알림 | Gateway·호출 서비스 → 각 서비스 | 모든 업무 API, /internal/\*\* | X-Internal-Token 없음, 서명 불일치(등록되지 않은 iss의 키), 60초 만료, aud가 받는 서비스 이름이 아님, X-User-Id가 토큰 sub와 다름. 정상 경로에서는 나지 않으므로 Gateway 우회나 잘못된 키 설정을 의심 | 경고 로그와 알림. Frontend에는 401로 전달되어 UNAUTHORIZED와 같이 처리됨 | AUTH-36·100 |
| 내부 | FORBIDDEN | 403 | 각 서비스 | 호출한 서비스·운영 알림 | 호출 서비스 → 각 서비스 | /internal/\*\* | 서명은 맞지만 API별 허용 목록에 그 iss가 없음(예: Community가 직원 생성 API 호출) | 설정·코드 오류로 보고 알림. 재시도하지 않음 | AUTH-100 |
| 내부 | EMAIL\_ALREADY\_USED | 409 | Auth | Member | Member → Auth | POST /internal/operators/staff | 직원으로 만들 이메일이 이미 운영자 계정에 있음 | 소속을 만들지 않고 같은 코드로 OWNER 화면에 응답 | AUTH-66, MEM-09 |
| 내부 | VALIDATION\_FAILED | 400 | Auth | Member | Member → Auth | POST /internal/operators/staff, PUT /auth/operators/staff/{uuid}/password | 초기 비밀번호·새 비밀번호가 정책(AUTH-15)에 맞지 않음 | 소속을 만들지 않고 같은 코드로 OWNER 화면에 응답 | AUTH-66·70 |
| 내부 | IDEMPOTENCY\_CONFLICT | 409 | Auth | Member | Member → Auth | POST /internal/operators/staff | 같은 멱등 키로 내용(이메일 등)이 다른 요청이 옴 | 버그로 보고 알림. 같은 키로 재시도하지 않음 | MEM-17 |
| 내부 | OPERATOR\_NOT\_FOUND | 404 | Auth | Member | Member → Auth | DELETE /internal/operators/staff/{operatorUuid} | 이미 삭제된 운영자 계정(재시도·복구 중) | 삭제 완료로 보고 소속 해제를 계속 진행 | MEM-15·17 |
| 내부 | PROFILE\_NOT\_FOUND | 404 | Member | Community | Community → Member | GET /internal/profiles/{userUuid}/nickname | 가입 처리 중이라 프로필이 아직 없음 | 글·댓글 작성을 거부하고 '가입 처리 중' 안내 | MEM-38, AUTH-25 |
| 내부 | PROFILE\_NOT\_FOUND | 404 | Member | Auth(탈퇴 처리) | Auth → Member | DELETE /internal/profiles/{userUuid} | 익명화할 프로필이 없음(프로필 생성 전에 탈퇴, 이미 익명화됨) | 완료로 보고 탈퇴 처리를 계속 진행 | MEM-06, AUTH-86 |
| 내부 | MEMBERSHIP\_NOT\_FOUND | 404 | Member | Auth·Temple·Booking 등 | 각 서비스 → Member | GET /internal/operators/{operatorUuid}/membership | 소속된 사찰이 없음(직원 해제, 사찰 등록 전) | 호출한 서비스가 Frontend에 FORBIDDEN 403으로 응답 | MEM-21, AUTH-64·70 |
| 내부 | (200 · allowed=false) | 200 | Member | Temple·Booking 등 | 각 서비스 → Member | POST /internal/operator-authorizations/check | 역할·권한이 없음, 권한 설정 데이터 누락(기본 권한을 주지 않음) | 호출한 서비스가 Frontend에 FORBIDDEN 403으로 응답 | MEM-28·32 |
| 내부 | (Booking 응답 실패·시간 초과) | - | Booking | Auth(탈퇴 스케줄러) | Auth → Booking | BK-50 탈퇴 가능 여부 조회 | Booking 장애·시간 초과로 진행 중인 예약·환불을 확인할 수 없음 | 탈퇴 완료를 보류하고 다음 스케줄러 실행 때 다시 확인 | AUTH-79·80 |

## E. 이벤트(Kafka) 처리 실패 — HTTP 응답 없음, 받는 서비스가 스스로 처리

| 이벤트 | 발행 → 소비 | 실패 상황 | 처리 | 근거 |
|---|---|---|---|---|
| ProfileCreationRequested | Auth → Member | Kafka 발행 실패(Kafka 장애) | outbox에서 간격을 늘려 재시도, 10회 넘으면 FAILED 기록·알림 | AUTH-19 ② |
| ProfileCreationRequested | Auth → Member | Member 처리 중 오류, 기본 닉네임 5회 연속 충돌 | 커밋하지 않아 다시 소비. 계속 실패하면 Auth가 10분 뒤 재발행, 24시간 넘으면 관리자 알림 | AUTH-19 ⑤, MEM-01 |
| ProfileCreationRequested | Auth → Member | 같은 eventId가 다시 옴, 프로필이 이미 있음 | 새로 만들지 않고 ProfileCreated를 다시 발행 | AUTH-19 ③ |
| ProfileCreated | Member → Auth | 계정이 이미 ACTIVE이거나 탈퇴함, 같은 eventId 중복 | 무시(processedEvents로 중복 확인) | AUTH-19 ④ |
| UserProfileUpdated | Member → Community | 순서가 뒤바뀌어 옛 이벤트가 늦게 옴 | sourceVersion이 저장된 값보다 낮으면 무시 | MEM-39 |
| BusinessApproved / BusinessRejected | Temple → Auth | 같은 eventId 중복, 대상 운영자 계정이 이미 없음 | 무시 | AUTH-62 |
| TempleUpserted | Temple → Member | 같은 eventId 중복, 일부 처리 실패 | 소속·권한을 중복 생성하지 않고 재처리 | MEM-36 |
| MarketingConsentChanged | Auth → Notification | 순서가 뒤바뀌어 옛 이벤트가 늦게 옴 | sourceVersion이 낮으면 무시 | AUTH-82·91 |

## F. 코드 정리 목록 — 지금 코드에서 바꿀 것 (auth·member·gateway)

| 서비스 | 지금 코드 | 확정 | 할 일 | 근거 |
|---|---|---|---|---|
| 공통 | 성공 응답에 error 필드가 빠지거나 실패 시 traceId 없음 | success·data·error 세 필드를 항상 내보냄(community 방식 @JsonInclude ALWAYS), traceId는 없으면 null | auth·member ApiResponse 수정 | 컨벤션 07 7.2 |
| Auth | INVALID\_REQUEST(@Valid 검증 실패에 사용) | VALIDATION\_FAILED | GlobalExceptionHandler.handleMethodArgumentNotValid | 컨벤션 05 |
| Auth | details {field, code, message} | details {field, reason} | ApiResponse.FieldViolation → ErrorDetail(field, reason) | 컨벤션 07 7.2 |
| Auth | INVALID\_JSON | INVALID\_REQUEST | 본문 읽기 실패·타입 불일치·기타 4xx | 컨벤션 05 |
| Auth | HTTP\_404 등 HTTP\_ + 상태코드 | NOT\_FOUND, METHOD\_NOT\_ALLOWED, INVALID\_REQUEST, INTERNAL\_SERVER\_ERROR | frameworkError를 community의 resolveErrorCode 방식으로 | 컨벤션 05 |
| Auth | INVALID\_SMS\_VERIFICATION\_CODE, INVALID\_SMS\_VERIFICATION\_TOKEN, SMS\_RESEND\_TOO\_SOON, SMS\_DELIVERY\_FAILED | 삭제 | 휴대전화 인증 없음(결정 8) | AUTH-06·73 |
| Auth | EMAIL\_ALREADY\_USED, INVALID\_EMAIL\_VERIFICATION\_CODE, INVALID\_EMAIL\_VERIFICATION\_TOKEN, EMAIL\_RESEND\_TOO\_SOON, EMAIL\_DELIVERY\_FAILED, INTERNAL\_SERVER\_ERROR | 그대로 유지 | - | - |
| Auth | (없음) | INVALID\_CREDENTIALS, LOGIN\_LOCKED, ACCOUNT\_SUSPENDED, ACCOUNT\_PENDING\_APPROVAL, INVALID\_ACCOUNT\_STATUS, SOCIAL\_AUTH\_FAILED, INVALID\_SOCIAL\_SIGNUP\_TOKEN, PASSWORD\_MISMATCH, INVALID\_REAUTH\_TOKEN, SOCIAL\_ACCOUNT\_ALREADY\_LINKED, LAST\_LOGIN\_METHOD, BUSINESS\_VERIFICATION\_FAILED, OPERATOR\_NOT\_FOUND, IDEMPOTENCY\_CONFLICT, UNAUTHORIZED, FORBIDDEN, NOT\_FOUND, METHOD\_NOT\_ALLOWED | 기능을 만들 때 추가 | B·D |
| Member | VALIDATION\_FAILED, NICKNAME\_TAKEN | 그대로 유지 | - | - |
| Member | AUTHENTICATION\_REQUIRED | UNAUTHORIZED | community·media와 이름 통일 | A |
| Member | INTERNAL\_ERROR | INTERNAL\_SERVER\_ERROR | auth·community·media와 이름 통일 | A |
| Member | INVALID\_COUNTRY\_CODE | VALIDATION\_FAILED(details.field=countryCode) | 입력 오류는 공통 코드 하나로 | A |
| Member | PROFILE\_ALREADY\_EXISTS | 삭제 | POST /internal/profiles 삭제와 함께(프로필은 이벤트로만 생성) | MEM-01 |
| Member | ApiError(code, message, traceId) | details 추가 | ErrorDetail(field, reason) 목록, 입력 오류일 때만 출력 | 컨벤션 07 7.2 |
| Member | (없음) | PROFILE\_NOT\_FOUND, STAFF\_NOT\_FOUND, STAFF\_ALREADY\_ASSIGNED, MEMBERSHIP\_NOT\_FOUND, FAVORITE\_TARGET\_NOT\_FOUND, INVALID\_REQUEST, FORBIDDEN, NOT\_FOUND, METHOD\_NOT\_ALLOWED | 기능을 만들 때 추가 | C·D |
| Gateway | 참고 코드는 401 본문이 {code, message} | 공통 Wrapper로 응답(success=false, error.code·message·traceId) | 인증 필터의 unauthorized 응답 | A |
| Gateway | (없음) | UNAUTHORIZED, ACCOUNT\_WITHDRAWAL\_PENDING, NOT\_FOUND, RATE\_LIMITED, SERVICE\_UNAVAILABLE, GATEWAY\_TIMEOUT | 기능을 만들 때 추가. Redis 장애는 401이 아니라 503 | A |
