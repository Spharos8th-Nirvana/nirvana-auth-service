# NIRVANA Auth·Member·Payment 명세

원본 엑셀 `NIRVANA-Auth-Member-Payment-명세-2026-11-30-0947.xlsx`(2026-11-30 09:47 판)을 시트별 마크다운으로 옮긴 문서다. 원본 시트 하나가 파일 하나다. 셀 색상(수정·추가 표시)은 옮기지 않았고, 각 행의 `구분`·`상태` 열로 구분한다.

auth-service와 member-service 저장소에 같은 내용을 둔다. 명세가 바뀌면 두 저장소를 함께 고친다.

**원칙: 코드가 명세와 다르면 명세에 맞춰 코드를 고친다.**

## 시트 목록

| 파일 | 원본 시트 | 내용 |
|---|---|---|
| [01-changelog.md](01-changelog.md) | 변경 이력 11-28 | 11/28 이후 바뀐 행의 변경 전·후와 근거(결정 번호) |
| [02-auth-requirements.md](02-auth-requirements.md) | Auth | Auth 요구사항 AUTH-01\~102 |
| [03-member-requirements.md](03-member-requirements.md) | Member | Member 요구사항 MEM-01\~45 |
| [04-member-default-permissions.md](04-member-default-permissions.md) | Member 기본 권한 | MANAGER·STAFF·TRAINEE 기본 권한표 |
| [05-payment-requirements.md](05-payment-requirements.md) | Payment | Payment 요구사항(PAY·CARD·VA·PG·REF·ERR) |
| [06-auth-api.md](06-auth-api.md) | Auth API | Auth API 경로·요청·응답·실패 코드 |
| [07-member-api.md](07-member-api.md) | Member API | Member API와 이벤트 계약 |
| [08-error-codes.md](08-error-codes.md) | 에러 코드 | 공통 응답 형식, 에러 코드 A\~F |
| [09-payment-api.md](09-payment-api.md) | Payment API | Payment API |
| [10-ddl-changes.md](10-ddl-changes.md) | DDL 반영 필요 | DDL에 반영할 변경 목록 |

## 확정한 결정 사항

명세 검토에서 빈 곳으로 남았던 항목을 2026-11-29\~30에 확정한 내용이다. 명세 본문과 다르게 읽힐 때는 이 표가 우선한다.

### 11/30 명세 반영분 (결정 31, 32)

| 항목 | 결정 |
|---|---|
| 토큰 전달 (결정 31) | accessToken·refreshToken·expiresIn을 응답 본문으로 준다. 프론트는 localStorage에 보관하고 `Authorization: Bearer`로 보낸다. 재발급·로그아웃은 본문에 refreshToken을 담는다. 쿠키와 CSRF는 쓰지 않는다(CSRF_INVALID 삭제). CORS는 프론트 주소만 허용한다. |
| 휴대전화 (결정 32) | 국내 번호만 받는다. 하이픈·공백을 제거한 뒤 `^01[016789][0-9]{7,8}$`(01X로 시작 10\~11자리)로 검증하고, 숫자만 저장·응답한다. E.164는 쓰지 않는다. DDL `phone VARCHAR(11)`. |
| 국가 코드 (결정 32) | 선택 항목이고 기본값이 없다. 선택하지 않으면 이름은 공통 규칙만 적용하고, 이벤트와 프로필에는 null로 담는다. `userProfiles.countryCode`는 NULL을 허용한다. |

### 11/29 확정

| 항목 | 결정 |
|---|---|
| 성별 | MALE / FEMALE / 미입력(null). userAccounts에 컬럼을 추가한다. |
| 이메일 대소문자 | 소문자로 정규화해 저장한다. |
| Redis 장애 에러 코드 | EMAIL_VERIFICATION_UNAVAILABLE 대신 공통 SERVICE_UNAVAILABLE(503)을 쓴다. |
| Kafka 소비 실패 | 정해진 횟수만 재시도한 뒤 DLT로 보낸다. 무한 재시도하지 않는다. |
| 로그인 잠금 | 없는 이메일도 실패 횟수를 세어 똑같이 잠근다(계정 존재 노출 방지). |
| 로그인 잠금 단위 | 일반·운영자·관리자 로그인을 따로 센다. |
| IP 요청 제한 | IP당 로그인 1분 20회. |
| blocked-account 키 유지 시간 | Access Token 수명 15분 + 여유. |
| 계정 정지 기능 | 이번 범위에서 제외한다. 상태값(INACTIVE·SUSPENDED)만 두고 정지·해제 API는 후순위로 남긴다. |
| 가입 시 이메일 중복 안내 | 유지한다(가입 편의를 위한 의도된 노출). |
| AUTH-79·82 상태 | 확정. |

### 11/30 추가 확정

| 항목 | 결정 |
|---|---|
| Kafka 이벤트 형식 | 모든 서비스가 AUTH-102 공통 envelope(`eventId`, `eventType`, `schemaVersion`, `occurredAt`, `producer`, `traceparent`, `payload`)를 쓴다. |
| outbox 10회 실패 알림 | 지금은 ERROR 로그만 남긴다. Slack 같은 메신저 연동은 나중에 한다. |
| 플랫폼 관리자 계정 | 배포할 때 SQL로 DB에 미리 넣는다. 관리자를 만드는 API는 두지 않는다. |
| 다른 기기 로그아웃 | OWNER가 직원 비밀번호를 초기화하면(AUTH-70) 그 직원의 모든 세션을 끊는다. 본인이 이메일을 바꾸면(AUTH-72) 현재 브라우저만 남기고 나머지 세션을 끊는다. |

미정 항목은 없다.

### 원본에 남은 오래된 메모

- Auth API 시트 가입 API의 "현재 구현은 15자·4종류 모두 요구하므로 수정 필요" 문구는 이미 고쳐진 내용이다. 비밀번호 규칙은 AUTH-15(8\~64자, 4종류 중 3종류 이상, 72바이트 이하)를 따른다.
- 변경 이력 시트 하단 메모의 "형식(E.164)" 표현은 결정 32로 대체됐다.
