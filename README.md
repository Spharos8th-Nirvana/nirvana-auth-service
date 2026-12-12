# NIRVANA Auth Service

## 서비스 개요

- 목적: 계정, 인증 세션, 약관 및 마케팅 동의를 관리합니다.
- 담당자 / 백업 리뷰어: <!-- GitHub 사용자 또는 팀 -->
- 소유 데이터와 운영 책임: `nirvana_auth` 스키마
- API 문서: [Swagger UI](http://localhost:8081/swagger-ui/index.html)
- 기본 포트 / 헬스체크: `8081` / `GET /actuator/health`

## 로컬 데이터베이스

공용 MySQL 8.4 인스턴스에서 `nirvana_auth` 스키마를 사용합니다.
DB 프로젝트의 `DB/nirvana-app` 폴더에서 `docker compose -f docker-compose.auth-member.yml up -d --wait mysql`을 실행합니다.
기본 로컬 접속 주소는 `127.0.0.1:13306`이며 `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD`로 변경할 수 있습니다.
공용 Compose에서 설정한 MySQL 비밀번호를 현재 셸의 `DB_PASSWORD`에 지정한 뒤 Auth를 시작합니다. 기본 로컬 서버 포트는 `8081`이며 `SERVER_PORT`로 변경할 수 있습니다.

## 로컬 실행

- 사전 요구사항은 JDK 21입니다.
- macOS와 Linux에서는 `./gradlew bootRun`, Windows PowerShell에서는 `.\gradlew.bat bootRun`으로 실행합니다.
- 기본 `local` 프로필은 Swagger UI를 활성화합니다. 다른 프로필에서는 API 문서와 Swagger UI가 기본으로 비활성화됩니다.
- JAR 빌드는 `./gradlew bootJar`로 확인합니다. GitHub Actions는 `develop`과 `main` 대상 PR에서 `build`로 테스트와 문서 생성까지 검증합니다.

개발과 기여 방법은 [CONTRIBUTING.md](CONTRIBUTING.md)를 참고하세요.

## 소셜 로그인과 회원가입

Auth 일반 회원용 OAuth입니다. 제공자별 앱에서 프론트 콜백 주소를 등록하고 아래 환경변수를 설정합니다.

| 제공자 | 클라이언트 ID | 클라이언트 시크릿 | 프론트 콜백 주소 |
| --- | --- | --- | --- |
| 카카오 | `AUTH_SOCIAL_KAKAO_CLIENT_ID` | `AUTH_SOCIAL_KAKAO_CLIENT_SECRET` | `AUTH_SOCIAL_KAKAO_REDIRECT_URI` |
| 네이버 | `AUTH_SOCIAL_NAVER_CLIENT_ID` | `AUTH_SOCIAL_NAVER_CLIENT_SECRET` | `AUTH_SOCIAL_NAVER_REDIRECT_URI` |
| 구글 | `AUTH_SOCIAL_GOOGLE_CLIENT_ID` | `AUTH_SOCIAL_GOOGLE_CLIENT_SECRET` | `AUTH_SOCIAL_GOOGLE_REDIRECT_URI` |

카카오 앱은 REST API 키와 클라이언트 시크릿을 사용합니다. 제공자 로그인 버튼을 연결할 때 다음 순서로 요청합니다.

1. 프론트는 암호학적 난수 32바이트를 소문자 16진수 `browserVerifier`로 만들고 현재 탭의 `sessionStorage`에 저장합니다. 그 64자 문자열의 SHA-256을 소문자 16진수로 인코딩해 `browserChallenge`로 사용합니다.
2. 같은 탭을 `GET /api/v1/auth/social/{provider}/authorize?browserChallenge=...`로 이동합니다. `provider`는 `KAKAO`, `NAVER`, `GOOGLE` 중 하나입니다. Auth가 5분 유효한 OAuth state를 생성하고 제공자 로그인 화면으로 리다이렉트합니다.
3. 프론트 콜백은 URL에서 `code`와 `state`를 읽고 URL에서 제거합니다. 탭에 저장해 둔 `browserVerifier`와 함께 `POST /api/v1/auth/social/{provider}/callback` 본문으로 보내고 사용한 검증값은 지웁니다.
4. 기존 회원은 일반 로그인과 같은 토큰 응답을 받습니다. 신규 회원은 10분 유효한 `socialSignupToken`과 제공자가 반환한 이메일을 받습니다. `POST /api/v1/auth/signup/social`에 가입 토큰, 이메일, 이름, 숫자로만 된 국내 휴대전화 번호와 필수 약관 동의를 보냅니다. 네이버가 반환한 이메일 또는 카카오·구글이 인증한 이메일과 가입 이메일이 정확히 일치하면 서비스 이메일 인증을 생략합니다. 이메일을 받지 못했거나 사용자가 다른 이메일을 입력하면 서비스 이메일 인증이 필요합니다. 이메일 인증이 필요하면 기존 가입 이메일 인증 API로 발급받은 `verificationToken`을 같이 보냅니다.
5. 이미 사용 중인 이메일에는 `409 EMAIL_ALREADY_USED`를 반환합니다. 가입 완료 계정의 Member 프로필은 기존 가입과 같은 이벤트 흐름으로 생성됩니다.

## 로그인 토큰 서명 키 (RS256)

Auth는 Access Token을 RSA 개인키로 서명하고, Gateway는 짝이 되는 공개키로 검증합니다. **키가 설정되지 않으면 Auth는 기동하지 않습니다.** 키 파일(`*.pem`)은 커밋하지 않습니다.

1. Git Bash에서 키 쌍을 만듭니다(2048비트 이상, PKCS#8).

   ```bash
   openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out auth-jwt-private.pem
   openssl pkey -in auth-jwt-private.pem -pubout -out auth-jwt-public.pem
   ```

2. Auth 실행 환경에 아래 값을 설정합니다. 로컬은 IntelliJ 실행 설정, 서버는 env 파일에 넣습니다.

   | 환경변수 | 값 |
   | --- | --- |
   | `AUTH_JWT_KEY_ID` | 키 이름(`kid`). 예: `auth-2026-11` |
   | `AUTH_JWT_PRIVATE_KEY` | `auth-jwt-private.pem` 내용 전체. 한 줄로 넣을 때는 줄바꿈을 `\n`으로 적습니다 |
   | `AUTH_JWT_ISSUER` | 선택. 기본값 `auth-service`. Gateway의 `gateway.jwt.issuer`와 같아야 합니다 |
   | `AUTH_JWT_ACCESS_TOKEN_TTL` | 선택. 기본값 `15m` |

3. 공개키(`auth-jwt-public.pem`)는 Gateway 설정 `gateway.jwt.public-keys.{kid}`에 넣습니다. 개인키는 config-repo에 올리지 않습니다.

테스트는 실행할 때마다 임시 키 쌍을 만들어 사용합니다.

## 이메일 회원가입 (Gmail)

Google 계정의 2단계 인증을 활성화하고 [앱 비밀번호](https://support.google.com/mail/answer/185833)를 발급합니다. IntelliJ 실행 설정이나 현재 셸에 아래 환경변수를 설정한 뒤 Auth를 시작합니다. 기존 MySQL 연결 설정도 필요합니다.

| 환경변수 | 값 |
| --- | --- |
| `GMAIL_SMTP_USERNAME` | 발신에 사용할 Gmail 주소 |
| `GMAIL_SMTP_APP_PASSWORD` | 해당 계정에서 발급한 앱 비밀번호 |
| `REDIS_HOST`, `REDIS_PORT` | 가입 이메일 인증 상태를 저장하는 Redis 주소. 기본값은 `127.0.0.1:6379` |
| `REDIS_PASSWORD` | Redis 인증을 사용하는 환경에 설정 |

| 요청 | JSON 본문 | 성공 응답 |
| --- | --- | --- |
| `POST /api/v1/auth/signup/email-verification/send` | `{"email":"확인할 수 있는 테스트 메일 주소"}` | `204`. 가입할 수 있는 이메일이면 인증번호를 발송합니다. 이미 가입된 이메일은 `409 EMAIL_ALREADY_USED`를 반환합니다. |
| `POST /api/v1/auth/signup/email-verification/verify` | `{"email":"발송 요청에 사용한 주소","code":"받은 6자리 코드"}` | `200`, `data.verificationToken` |

인증번호는 발송 후 5분 동안 유효합니다. 가입 토큰은 인증번호 확인에 성공한 시점부터 30분 동안 유효합니다. 로컬 테스트에서는 발송 후 1분이 지나야 재발송할 수 있고, 코드 확인에 5회 실패하면 새 코드를 받아야 합니다. 인증 상태는 Redis에 저장합니다. Redis에 접근할 수 없으면 가입 인증은 `503 SERVICE_UNAVAILABLE`로 응답합니다. 로컬 Auth는 Gmail SMTP를 사용해 테스트 메일을 실제 주소로 보냅니다. 필수 약관에 동의한 뒤 발송·검증을 진행합니다. `POST /api/v1/auth/signup`에는 이메일, 인증 증빙(`verificationToken`), 나머지 가입 정보 및 필수 약관 동의 여부를 전달합니다. 가입 시 이메일 중복을 다시 확인합니다. 배포용 Notification 발송은 후속 단계입니다.

가입 요청에는 닉네임을 입력하지 않습니다. Auth는 MySQL에 `PENDING_REGISTRATION` 계정과 `ProfileCreationRequested` 이벤트를 함께 저장한 뒤 `201 Created`와 `data.userUuid`, `data.status`(`PENDING_REGISTRATION`)를 반환합니다. Auth는 Member의 `ProfileCreated` 이벤트를 받으면 대기 계정을 `ACTIVE`로 전환합니다. 이벤트의 `eventId`는 같은 트랜잭션에서 `processedEvents`에 기록해, 같은 이벤트가 다시 와도 한 번만 반영합니다. `eventId`가 없는 이전 형식 이벤트는 기록 없이 반영하며, 전환은 `PENDING_REGISTRATION`일 때만 일어납니다.

### Kafka 소비 실패 처리

- 프로필 완료와 운영자 심사 결과 소비에서 형식 오류는 즉시 DLT로 보냅니다. DB 등 일시 오류는 1초부터 두 배씩, 최대 60초 간격으로 누적 대기 10분까지 재시도합니다.
- DLT는 `nirvana.dlt.{컨슈머 그룹}`입니다. 기본 그룹 기준 `nirvana.dlt.auth-profile-completion`과 `nirvana.dlt.auth-owner-review`를 원본과 같은 파티션 수로 미리 생성합니다. DLT 발행이 실패하면 원본 오프셋은 커밋하지 않습니다.
- 원인을 해결한 뒤 원본 토픽에 기존 키와 본문으로 재발행합니다. 처리된 eventId는 중복 반영을 막습니다.

### 가입 후 프로필 생성 이벤트

- 기존 Auth DDL의 `outboxEvents` 테이블을 사용합니다. 발행기는 Kafka 전송에 성공하면 이벤트를 `PUBLISHED`로 표시하고, 1~9번째 실패 후에는 `nextAttemptAt` 이후 다시 시도합니다. 10번째 실패에서 `FAILED`로 전환하고 ERROR 로그를 남깁니다. 원인을 해결한 뒤 해당 행의 `attemptCount`를 0으로 초기화하고 `nextAttemptAt`을 현재 UTC 시각으로 지정해 `PENDING`으로 되돌리면 재발행할 수 있습니다.
- Kafka 연결은 `KAFKA_BOOTSTRAP_SERVERS`, 발행 토픽은 `AUTH_PROFILE_CREATION_REQUESTED_TOPIC`, 완료 이벤트 토픽은 `MEMBER_PROFILE_COMPLETED_TOPIC`으로 설정합니다. 발행 토픽 기본값은 `nirvana.auth.profile-creation-requested`이고 파티션 키는 사용자 UUID입니다. 예전 토픽 `nirvana.auth.user`(`AUTH_USER_TOPIC`)는 쓰지 않습니다.
- `aws`를 포함해 가입을 제공하는 환경에는 Kafka와 Member 연결이 필요합니다. 프로필 완료 리스너는 기본 활성화되며, 전체 가입 흐름을 검증하려면 가입 후 계정이 `ACTIVE`로 전환되는지 확인합니다. `AUTH_PROFILE_COMPLETION_ENABLED=false`는 완료 이벤트 소비가 필요 없는 환경에서 사용합니다.
- 이벤트는 공통 봉투(AUTH-102, `schemaVersion` 1)로 보내고 `payload`에는 `userUuid`, `name`, `countryCode`(국가 미선택이면 null)가 들어갑니다. outbox `eventId`는 봉투 `eventId`와 같습니다. Member가 이벤트를 받아 기본 닉네임과 프로필을 생성하는 계약입니다.
- 새 토픽과 두 메시지 형식을 수신하는 Member 버전(#76)을 먼저 배포합니다. 전환 시 기존 outbox에 남아 있는 평면 형식 이벤트도 같은 eventId로 새 토픽에 발행됩니다.
- 완료 이벤트(`ProfileCreated`)는 공통 봉투(AUTH-102)로 받습니다. `eventId`는 최상위에서, `userUuid`·`requestEventId`는 `payload`에서 읽고 `schemaVersion`은 1만 받습니다. Member가 봉투로 전환하는 동안에는 `payload`가 없는 이전 평면 형식도 받습니다. 형식이 잘못됐거나 레코드 키가 `userUuid`와 다르면 DLT로 보냅니다.
- 완료 이벤트 토픽은 양쪽에서 `MEMBER_PROFILE_COMPLETED_TOPIC`으로 설정합니다. 기본값은 `nirvana.member.profile-created`입니다. Auth 소비자 그룹 기본값은 `auth-profile-completion`이며 `AUTH_PROFILE_COMPLETION_GROUP_ID`로 변경할 수 있습니다.

### 마케팅 수신 동의 이벤트

- 가입할 때 계정과 같은 트랜잭션에서 `marketingConsents` 행과 `MarketingConsentChanged` 이벤트를 저장합니다. 동의를 변경해 값이 실제로 바뀔 때도 같은 이벤트를 저장합니다. Notification은 이 이벤트로 발송용 사본(`marketingConsentReplicas`)을 갱신합니다.
- 토픽은 `AUTH_MARKETING_CONSENT_TOPIC`으로 설정하고 기본값은 `nirvana.auth.marketing-consent-changed`입니다. 파티션 키는 사용자 UUID입니다.
- 메시지는 공통 envelope(AUTH-102) `{eventId, eventType, schemaVersion, occurredAt, producer, traceparent, payload}` 형식입니다. `schemaVersion`은 `1`, `producer`는 `auth-service`이고 `traceparent`는 분산 추적을 도입하기 전까지 `null`입니다.
- `payload`는 `{userUuid, emailAllowed, smsAllowed, sourceVersion}`입니다. `sourceVersion`은 `marketingConsents.version`이며, 소비자는 저장된 값보다 낮은 이벤트를 무시합니다.

입력값 검증에 실패하면 `400 VALIDATION_FAILED`와 `error.details` 배열을 반환합니다. 각 항목의 `field`는 요청 JSON의 필드 이름이고 `reason`은 표시할 문구입니다. 예를 들어 필수 약관에 동의하지 않으면 `field`가 `requiredTermsAgreed`인 항목이 내려갑니다. JSON 본문을 읽을 수 없거나 타입이 맞지 않으면 `400 INVALID_REQUEST`입니다. 오류 코드는 팀 공통 코드(`UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `METHOD_NOT_ALLOWED`, `SERVICE_UNAVAILABLE`, `INTERNAL_SERVER_ERROR`)와 Auth 업무 코드를 씁니다.

## 일반 회원 로그인

`POST /api/v1/auth/login`에 `{"email", "password"}`를 보내면 `200`과 `data.accessToken`, `refreshToken`, `expiresIn`(초), `accountUuid`, `accountType`(`USER`), `status`를 반환합니다. 실행하려면 위의 서명 키와 Redis가 필요합니다.

- `ACTIVE`, `PENDING_REGISTRATION`, `WITHDRAWN_PENDING` 계정이 로그인할 수 있습니다. 프론트는 `status`로 화면을 구분합니다.
- 이메일이 없거나 비밀번호가 틀리면 둘을 구분하지 않고 `401 INVALID_CREDENTIALS`를 반환합니다. 비밀번호가 맞은 `INACTIVE`·`SUSPENDED` 계정은 `403 ACCOUNT_SUSPENDED`입니다.
- 같은 이메일로 5회 연속 실패하면 5분 동안 `429 LOGIN_LOCKED`를 반환합니다. 없는 이메일도 똑같이 셉니다. 마지막 실패 후 5분 동안 실패가 없거나 로그인에 성공하면 횟수가 초기화됩니다. 운영자·관리자 로그인과는 따로 셉니다.
- 로그인할 때마다 브라우저 세션(`sid`)이 새로 생기고 Redis에 저장됩니다. Refresh Token은 14일, 최초 로그인부터 최대 30일까지 재발급할 수 있습니다.

## 운영자 로그인

`POST /api/v1/auth/operators/login`에 `{"email", "password"}`를 보내면 일반 회원 로그인과 같은 형식으로 `200`을 반환하고 `accountType`은 `OPERATOR`입니다. `operatorAccounts`에서 이메일로 계정을 찾습니다.

- `ACTIVE` 계정만 로그인할 수 있습니다. 비밀번호가 맞은 `INACTIVE`·`SUSPENDED` 계정은 `403 ACCOUNT_SUSPENDED`, 수동 심사 중인 `PENDING_APPROVAL` 계정은 `403 ACCOUNT_PENDING_APPROVAL`입니다.
- 이메일이 없거나 비밀번호가 틀리면 상태와 관계없이 `401 INVALID_CREDENTIALS`입니다. 실패 횟수와 5분 잠금은 일반 회원 로그인과 같고, 횟수는 따로 셉니다.
- 운영자 역할·소속 사찰은 토큰에 넣지 않습니다. Member에서 확인합니다.
- OWNER 가입 접수에는 아래 Kafka 설정이 필요합니다. 로그인만 로컬에서 확인하려면 `operatorAccounts`에 bcrypt 해시로 테스트 행을 넣습니다.

### OWNER 가입과 사업자 심사

`POST /api/v1/auth/operators/signup`에 이메일 인증 토큰, 계정 정보, 필수 약관 동의, 사업자 정보와 증빙 1~5개를 `documents` 배열로 보냅니다. 각 항목은 `mediaUuid`, `storageKey`, `originalFileName`, `mimeType`, `fileSize`를 포함합니다. Auth가 대기 계정, 가입 신청, Outbox를 커밋한 뒤 `202 Accepted`와 `operatorUuid`, `applicationUuid`, `statusToken`, `status=PENDING_DOCUMENT`를 반환합니다.

`mediaUuid`는 Next.js 서버가 발급한 소문자 UUID입니다. `storageKey`는 `documents/{mediaUuid}.{pdf|jpg|png}` 형식이고 MIME 유형은 각각 `application/pdf`, `image/jpeg`, `image/png`입니다. `fileSize`는 바이트 단위이며 최대 10,485,760입니다. Media는 전달된 메타데이터를 검증합니다. 실제 S3 객체 확인이 필요한 경우 업로드를 처리하는 Next.js 서버에서 수행합니다.

`GET /api/v1/auth/operators/signup/{applicationUuid}`에 `X-Signup-Status-Token` 헤더를 보내면 `status`와 실패 시 `reasonCode`를 조회할 수 있습니다. 토큰은 응답을 받은 클라이언트에 보관합니다. 브라우저에서 호출하려면 Gateway에 조회 경로와 헤더를 허용해야 합니다.

- Media 증빙 등록 성공 시 `PENDING_REVIEW_SUBMISSION`으로 이동합니다. Temple 접수 확인을 받으면 `PENDING_REVIEW`로 이동합니다.
- 증빙 등록 또는 심사 접수가 실패하면 신청은 각각 `DOCUMENT_FAILED`, `REVIEW_SUBMISSION_FAILED`에 남습니다. 대기 계정을 삭제해 새 이메일 인증과 업로드 세션으로 다시 신청할 수 있습니다.
- 기존 `BusinessApproved` 수신 시 `APPROVED`로 이동하고 계정을 활성화합니다. `BusinessRejected` 수신 시 `REJECTED`로 이동하고 계정을 삭제한 뒤 기존 반려 메일을 보냅니다.

| Kafka 토픽 | 이벤트 |
| --- | --- |
| `nirvana.auth.operator-document-registration-requested` | `OperatorDocumentRegistrationRequested` |
| `nirvana.media.operator-document-registration-result` | `OperatorDocumentRegistered`, `OperatorDocumentRegistrationFailed` |
| `nirvana.auth.owner-review-requested` | `OwnerReviewRequested` |
| `nirvana.temple.owner-review-submission-result` | `OwnerReviewSubmitted`, `OwnerReviewSubmissionFailed` |
| `nirvana.temple.business-review-decided` | `BusinessApproved`, `BusinessRejected` |

신규 이벤트는 기존 공통 봉투의 `schemaVersion=1`을 사용하고 레코드 키는 `applicationUuid`입니다. 증빙 등록 실패 코드는 `INVALID_DOCUMENT` 또는 `MEDIA_ALREADY_EXISTS`입니다. 심사 접수 실패의 `reasonCode`는 영문 대문자, 숫자, 밑줄을 사용하는 80자 이하 코드입니다. 기존 승인·반려 이벤트는 `operatorUuid` 키를 유지합니다.

배포 전 Auth 데이터베이스에 [ownerApplications DDL](docs/sql/owner-applications.sql)을 적용하고, 네 신규 토픽과 `nirvana.dlt.auth-owner-signup`을 생성합니다. DLT 파티션 수는 두 결과 토픽의 최대 파티션 수 이상이어야 합니다. 가입 API 전환은 Media·Temple 이벤트 처리와 프론트 요청 전환에 맞춰 배포합니다.

### 직원 계정

OWNER의 직원 관리 공개 API는 Member가 가지고, Auth는 운영자 로그인 계정만 다룹니다(AUTH-65~70). 서비스 간 `/internal/**` 호출은 `X-Internal-Token`으로 인증합니다.

- `POST /internal/operators/staff`: Member가 `{"email", "password"}`와 `Idempotency-Key` 헤더(100자 이하)로 호출합니다. 바로 로그인할 수 있는 `ACTIVE` 계정을 만들고 `201`과 `operatorUuid`, `status`를 반환합니다.
  - 같은 키로 다시 보내면 처음 만든 계정을 돌려줍니다. 키는 Redis `auth:staff-creation:{key}`에 24시간 보관합니다.
  - 다른 운영자 계정의 이메일이면 `409 EMAIL_ALREADY_USED`, 같은 키에 다른 이메일이면 `409 IDEMPOTENCY_CONFLICT`입니다.
- `DELETE /internal/operators/staff/{operatorUuid}`: 계정을 Hard Delete하고 모든 세션을 끊은 뒤 `204`를 반환합니다. 이미 없으면 `404 OPERATOR_NOT_FOUND`이고, Member는 삭제 완료로 처리합니다.
- `PUT /api/v1/auth/operators/staff/{operatorUuid}/password`: OWNER가 `{"newPassword"}`로 호출합니다. Member `GET /internal/operators/{operatorUuid}/membership`으로 호출자가 OWNER이고 대상이 같은 사찰의 OWNER 아닌 직원인지 확인합니다. 비밀번호를 바꾸고 그 직원의 세션을 모두 끊은 뒤 `204`를 반환합니다.
  - 권한이 없으면 `403 FORBIDDEN`, 직원 계정이 없으면 `404 OPERATOR_NOT_FOUND`, Member를 부를 수 없으면 `503 SERVICE_UNAVAILABLE`입니다.
  - 기본적으로 Eureka에서 `member-service`를 찾습니다. Eureka 없이 실행하는 로컬에서는 `AUTH_MEMBER_BASE_URL`(예: `http://localhost:8082`)로 주소를 지정할 수 있습니다.

### 운영자 이메일 변경

로그인한 사찰 운영자(OWNER·직원)가 본인 로그인 이메일을 바꿉니다(AUTH-105). 일반 회원 이메일 변경(AUTH-72)과 같은 순서이며, 인증번호·증빙은 Redis `auth:operator-email-change:*`로 회원용과 나눠 씁니다.

- `POST /api/v1/auth/operators/me/email-verification/send`: `{"email"}`. 다른 운영자 계정(본인 현재 이메일 포함)이 쓰는 이메일이면 `409 EMAIL_ALREADY_USED`, 1분 안 재발송은 `429 EMAIL_RESEND_TOO_SOON`입니다.
- `POST /api/v1/auth/operators/me/email-verification/verify`: `{"email", "code"}`. 맞으면 `200`과 `verificationToken`(이 계정·이 이메일 전용, 30분)을 돌려줍니다.
- `PATCH /api/v1/auth/operators/me/email`: `{"email", "verificationToken"}`. 중복을 다시 확인해 바꾸고, 요청한 브라우저 세션(`X-Session-Id`)만 남기고 나머지 세션을 끊은 뒤 `200`과 `email`을 돌려줍니다. 세션을 끊지 못하면 이메일도 그대로입니다.
- 운영자가 아닌 토큰은 `403 FORBIDDEN`, 계정이 없으면 `401 UNAUTHORIZED`입니다.

## 관리자 로그인

`POST /api/v1/auth/admins/login`에 `{"email", "password"}`를 보내면 같은 형식으로 `200`을 반환하고 `accountType`은 `ADMIN`입니다. `admins`에서 삭제되지 않은(`deletedAt`이 없는) 계정을 이메일로 찾습니다.

- `ACTIVE` 계정만 로그인할 수 있습니다. 비밀번호가 맞은 `INACTIVE`·`SUSPENDED` 계정은 `403 ACCOUNT_SUSPENDED`입니다.
- 이메일이 없거나, 삭제됐거나, 비밀번호가 틀리면 `401 INVALID_CREDENTIALS`입니다. 실패 횟수와 5분 잠금은 일반 회원·운영자 로그인과 따로 셉니다.
- `role`(`ADMIN`·`SUPER_ADMIN`)은 토큰에 넣지 않습니다. 지금은 두 역할의 권한 차이가 없습니다.
- 관리자 계정은 배포 때 SQL로 넣으며 생성 API는 없습니다.

## 토큰 재발급·로그아웃

| 요청 | JSON 본문 | 응답 |
| --- | --- | --- |
| `POST /api/v1/auth/token/refresh` | `{"refreshToken"}` | `200`, `data.accessToken`, `refreshToken`(새 값), `expiresIn`. 보낸 refreshToken은 더 쓸 수 없습니다. 무효·이미 사용·30일 초과면 `401 UNAUTHORIZED` |
| `POST /api/v1/auth/logout` | `{"refreshToken"}` (없어도 됨) | 항상 `204`. 그 브라우저의 세션만 끊고, `auth:revoked-sid:{sid}`를 남은 Access 수명만큼 등록합니다 |

- 이미 사용한 refreshToken이 다시 오면 탈취로 보고 그 세션을 끊습니다. 프론트는 동시에 401을 받아도 재발급을 한 번만 보내야 합니다(AUTH-98).
- Redis에 접근할 수 없으면 두 API 모두 `503 SERVICE_UNAVAILABLE`입니다. 로그아웃도 세션을 끊지 못한 경우 204 대신 503으로 알립니다.

## 로그인이 필요한 API (내부 인증 시크릿)

프론트는 `Authorization: Bearer {accessToken}`만 보냅니다. Gateway가 Access Token을 검증(서명·만료·Redis 차단)한 뒤 클라이언트가 보낸 신원·시크릿 헤더를 지우고, `X-User-Id`(계정 UUID), `X-Account-Type`, `X-Internal-Token`(공유 시크릿)을 붙여 Auth로 넘깁니다. 익명 요청에는 세 헤더가 모두 없습니다.

Auth는 공통 패키지로 `X-Internal-Token`과 요청자 정보를 검증합니다. Auth가 다른 서비스의 `/internal/**`을 호출할 때는 토큰을 붙이지 않습니다(결정 34).

| 경우 | 응답 |
| --- | --- |
| 시크릿이 없거나 다름 | `401 INVALID_INTERNAL_TOKEN` |
| `X-User-Id`가 없거나 UUID가 아님, `X-Account-Type`이 없음 | `401 UNAUTHORIZED` |
| 일반 회원(`USER`)이 아님 | `403 FORBIDDEN` |

| 환경변수 | 값 |
| --- | --- |
| `INTERNAL_TOKEN_SECRET` | Gateway → 서비스 요청을 검증하는 공유 시크릿(32자 이상). Gateway와 값이 같아야 합니다. 서버 env(secret)로만 두고 config-repo에 올리지 않습니다 |

서비스 간 `/internal/**` 호출은 인증하지 않습니다(결정 34). Gateway가 `/internal/**`을 라우팅하지 않아 외부에서 닿지 않으므로, 헤더 없이 온 내부 호출은 통과합니다. 헤더를 붙여 보내면 위 표처럼 검증합니다.

Auth가 기동하려면 32자 이상의 시크릿이 필요합니다.

`GET /api/v1/auth/me`는 `200`과 `data.userUuid`, `email`, `phone`, `gender`, `signupType`, `status`, `requiredTermsAgreedAt`(UTC)을 반환합니다. `gender`는 `MALE`·`FEMALE`이고, 가입할 때 선택하지 않았으면 `null`입니다. 계정이 없거나 탈퇴 완료(`WITHDRAWN`)면 `401 UNAUTHORIZED`입니다.

### 계정 정보 변경

`PUT /api/v1/auth/me`에 `{"phone", "gender"}`를 보내면 휴대전화와 성별을 통째로 교체하고 `200`과 조회와 같은 형식의 변경 후 계정 정보를 반환합니다.

- `phone`은 필수이며 국내 휴대전화 번호만 받습니다(01X로 시작하는 숫자 10~11자리, `^01[016789][0-9]{7,8}$`). 하이픈·공백은 프론트가 빼고 보내며, 들어 있으면 거절합니다. 인증·중복 검사는 하지 않습니다. 위반하면 `400 VALIDATION_FAILED`(`field`: `phone`)입니다.
- `gender`는 `MALE`·`FEMALE`이며, 보내지 않거나 `null`이면 미입력으로 저장합니다. 그 밖의 값은 `400 INVALID_REQUEST`입니다.
- 계정이 없거나 탈퇴 완료(`WITHDRAWN`)면 `401 UNAUTHORIZED`, 일반 회원이 아니면 `403 FORBIDDEN`입니다.
- 이름·닉네임·국가는 Member의 `PUT /profiles/me`, 이메일·비밀번호는 별도 API로 바꿉니다. 회원정보 화면은 바뀐 쪽 API만 호출합니다.

| 요청 | JSON 본문 | 응답 |
| --- | --- | --- |
| `GET /api/v1/auth/me/marketing-consents` | 없음 | `200`, `data.emailAllowed`, `smsAllowed`, `emailConsentedAt`, `smsConsentedAt`(UTC, 동의한 적이 없으면 `null`) |
| `PATCH /api/v1/auth/me/marketing-consents` | `{"emailAllowed", "smsAllowed"}` 중 하나 이상 | `200`, 변경 후 값(조회와 같은 형식). 둘 다 없으면 `400 VALIDATION_FAILED`(`field`: `anyConsentPresent`) |

- 보낸 항목만 바꿉니다. 거부에서 동의로 바뀐 항목만 동의 시각을 갱신하고, 동의를 철회해도 마지막 동의 시각은 남깁니다.
- 값이 실제로 바뀌면 `MarketingConsentChanged`를 발행하고, 같은 값을 다시 보내면 발행하지 않습니다.
- 동의 저장 도입 전에 가입해 동의 행이 없는 계정은 조회 시 모두 거부로 보고, 변경 시 행을 새로 만듭니다.
- 계정이 없거나 탈퇴 완료(`WITHDRAWN`)면 `401 UNAUTHORIZED`입니다. SMS 동의는 저장만 하고 현재 SMS 발송은 없습니다.

### 비밀번호 변경

`PUT /api/v1/auth/me/password`에 `{"currentPassword", "newPassword", "newPasswordConfirmation"}`을 보내면 `204`입니다.

- 새 비밀번호는 가입과 같은 정책(AUTH-15)을 따릅니다. 위반하거나 확인값이 다르면 `400 VALIDATION_FAILED`이고 `field`는 `newPassword`·`newPasswordConfirmation`입니다.
- 현재 비밀번호가 틀리면 `400 PASSWORD_MISMATCH`(재발급을 일으키지 않도록 401이 아님), 소셜 전용 계정이면 `403 FORBIDDEN`입니다.
- 요청한 브라우저의 세션은 유지하고 같은 계정의 다른 세션은 모두 끊습니다. 끊긴 세션은 Refresh Token을 지우고 `auth:revoked-sid:{sid}`를 남은 Access 수명만큼 등록해, 기존 Access로 접근하거나 재발급할 수 없습니다.
- 현재 세션은 Gateway가 Access Token의 `sid`로 붙이는 `X-Session-Id` 헤더로 알아냅니다. 헤더가 없거나 이 계정의 살아 있는 세션이 아니면 `401 UNAUTHORIZED`입니다.
- 계정별 세션 목록은 Redis `auth:account-sessions:{accountUuid}` 집합에 로그인할 때 넣고, 마지막 로그인부터 세션 최대 수명(30일) 동안 보관합니다. 이 기능 배포 전에 만든 세션은 목록에 없어 끊기지 않습니다.
- 세션을 먼저 끊고 비밀번호를 저장합니다. Redis 장애로 세션을 끊지 못하면 `503 SERVICE_UNAVAILABLE`이고 비밀번호도 바뀌지 않습니다.

## 비밀번호 재설정

로그인하지 않은 일반 회원이 가입 이메일 인증으로 비밀번호를 바꿉니다. 로그인 이메일 찾기는 제공하지 않습니다(고객 문의 안내). 세 API 모두 Gateway 공개 경로입니다.

| 요청 | JSON 본문 | 응답 |
| --- | --- | --- |
| `POST /api/v1/auth/password-reset/email-verification/send` | `{"email"}` | `204` |
| `POST /api/v1/auth/password-reset/email-verification/verify` | `{"email", "code"}` | `200`, `data.resetToken` |
| `POST /api/v1/auth/password/reset` | `{"email", "resetToken", "newPassword", "newPasswordConfirmation"}` | `204` |

- 계정이 있는지 알리지 않도록 발송은 항상 같은 `204`입니다. 비밀번호가 있고 탈퇴 완료(`WITHDRAWN`)가 아닌 계정에만 메일을 보내고, 계정이 없거나 소셜 전용·탈퇴 완료면 메일 없이 같은 Redis 상태만 남깁니다. 그래서 1분 재발송 제한(`429 EMAIL_RESEND_TOO_SOON`)도 계정 유무와 관계없이 똑같습니다. 메일 발송 실패는 `503 EMAIL_DELIVERY_FAILED`입니다.
- 정지(`SUSPENDED`)·비활성 계정도 재설정할 수 있지만 로그인 제한(`403 ACCOUNT_SUSPENDED`)은 그대로입니다.
- 인증번호는 5분 유효하고 5회 틀리면 무효(`400 INVALID_EMAIL_VERIFICATION_CODE`)입니다. `resetToken`은 30분·1회용입니다. Redis 키는 `auth:password-reset:{…}`로 가입 인증(`auth:signup:{…}`)과 나눠, 가입 인증 토큰으로 재설정하거나 그 반대로 쓸 수 없습니다.
- 새 비밀번호는 가입과 같은 정책(AUTH-15)을 따르며 위반하거나 확인값이 다르면 `400 VALIDATION_FAILED`입니다. `resetToken`이 만료·사용됨·이메일 불일치면 `400 INVALID_EMAIL_VERIFICATION_TOKEN`입니다.
- 성공하면 그 계정의 세션을 모두 끊습니다. 정리 방식은 비밀번호 변경과 같고, 계정별 세션 목록이 생기기 전에 만든 세션은 끊지 못합니다. 세션을 먼저 끊고 비밀번호를 저장하므로 Redis 장애면 `503 SERVICE_UNAVAILABLE`이고 비밀번호는 바뀌지 않으며 `resetToken`은 다시 쓸 수 있습니다.
- 성공하면 일반 회원 로그인의 실패 횟수와 5분 잠금도 지웁니다.

## API 문서

- 이메일 인증과 회원가입 API는 실행 프로필과 관계없이 등록됩니다. `local` 프로필은 기본값이며, 로컬 주소에서 Swagger UI와 `/v3/api-docs`를 제공합니다.
- `./gradlew restDocs` 또는 Windows에서 `.\gradlew.bat restDocs`를 실행하면 테스트를 거쳐 `build/docs/auth-api.md`를 생성합니다. 요청·응답 예시는 테스트 입력만 사용합니다.

로컬 Redis를 띄운 뒤 환경변수 AUTH_TEST_REDIS_PORT에 그 포트를 지정하고 Gradle uild를 실행하면 Redis 가입 인증 통합 테스트도 실행됩니다.

## 메트릭 수집 (Prometheus)

- `GET /actuator/prometheus`를 서비스 포트로 노출합니다(actuator는 `health`, `prometheus`만 열림). Prometheus 수집 대상은 `<서버 주소>:<서비스 포트>`, `metrics_path: /actuator/prometheus`입니다.
- 이 경로는 내부 인증 필터를 거치지 않으므로, 서버 포트가 외부에 열려 있으면 보안 그룹으로 Prometheus 서버만 허용해야 합니다.

## 회원 최종 탈퇴

최종 탈퇴 배치는 기본 비활성입니다. Booking과 Member의 내부 API 계약 및 배포를 확인한 후
`AUTH_WITHDRAWAL_COMPLETION_ENABLED=true`, `AUTH_WITHDRAWAL_BOOKING_URL`(경로에 `{userUuid}` 포함),
`AUTH_WITHDRAWAL_MEMBER_BASE_URL`을 설정합니다. Booking 응답의 제안 계약은 `success: true` 및
`data.eligible: true`입니다. Member는 익명화 완료 시 `DELETE /internal/profiles/{userUuid}`에 `204`를 응답하며,
`404 PROFILE_NOT_FOUND`도 완료로 처리합니다. 익명화 요청은 재시도할 수 있어야 합니다.

## 공통 내부 인증 패키지

Gradle과 Docker 빌드는 `com.nirvana:nirvana-internal-auth-filter:0.1.1`을 GitHub Packages에서 받습니다. Actions의 `NIRVANA_PACKAGES_USER` 변수와 `NIRVANA_PACKAGES_TOKEN` Secret을 사용합니다. 로컬 빌드에서도 같은 이름의 환경변수를 사용합니다.

실행 환경에는 Gateway와 같은 32자 이상의 `INTERNAL_TOKEN_SECRET`을 설정합니다. 서비스 간 `/internal/**` 요청은 인증하지 않으므로 `X-Internal-Token`을 붙이지 않습니다(결정 34).
