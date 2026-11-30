# Auth 요구사항

> 원본: `NIRVANA-Auth-Member-Payment-명세-2026-11-30-0947.xlsx`의 `Auth` 시트. 내용은 원본 그대로 옮겼고, 셀 색상 표시는 옮기지 않았다.

| ID | 영역 | 기능명 | 상세 요구사항 | 담당 | 상태 |
|---|---|---|---|---|---|
| AUTH-01 | 1. 일반 회원가입 | 일반 회원가입 | 필수 약관 동의 → 이메일 중복 확인 및 인증 → 가입 정보 입력 → 가입 제출 순으로 진행한다. 일반 회원과 사찰 운영자 계정은 별도로 관리한다. | Frontend / Auth | 확정 |
| AUTH-02 | 1. 일반 회원가입 | 필수 정보 입력 | 이메일, 비밀번호, 비밀번호 확인, 이름, 휴대전화 번호(국내 번호, 예: 010-1234-5678, AUTH-95)를 필수로 입력한다. 휴대전화 번호는 연락용이며 SMS 인증은 하지 않는다(AUTH-10). 이메일을 로그인 식별자로 사용한다. 닉네임은 가입 때 입력받지 않고 Member가 기본 닉네임을 부여하며, 회원은 가입 후 언제든 변경할 수 있다(MEM-01·03). | Frontend | 확정(11/30 수정) |
| AUTH-03 | 1. 일반 회원가입 | 선택 정보 입력 | 성별은 선택적으로 입력한다. 국가 코드도 선택 항목이며, 미리 선택된 기본값 없이 비워 둔 채 가입할 수 있다. 생년월일과 CI는 수집하지 않는다. | Frontend / Auth | 확정(11/30 수정) |
| AUTH-04 | 1. 일반 회원가입 | 이메일 중복 확인 및 인증번호 발송 | 인증번호 받기 버튼 하나로 이메일 중복을 확인하고 발송한다. 사용 가능한 이메일에만 인증번호를 보내고, 이미 가입된 이메일은 안내한다. | Auth | 확정 |
| AUTH-05 | 1. 일반 회원가입 | 이메일 중복 확인 | 가입 제출 시 이메일 중복을 다시 확인한다. 탈퇴가 완료되지 않은 일반 회원의 이메일은 재사용할 수 없으며, 동시에 가입을 요청해도 DB 유일성 제약으로 중복 저장을 방지한다. | Auth | 확정 |
| AUTH-06 | 1. 일반 회원가입 | 휴대전화 중복 확인 | 휴대전화 번호는 인증하지 않으므로 중복을 막지 않는다. 같은 번호로 여러 계정을 만들 수 있다(가족·단체 예약자 등). 계정 식별은 이메일로만 한다. 인증 없는 연락처에 유일성 제약을 걸면 남의 번호 선점·오타로 실제 주인이 가입하지 못하는 문제만 생기므로 걸지 않는다. 악용이 문제가 되면 국내 번호 SMS 인증과 중복 금지를 함께 도입한다. | Auth | 확정(11/29 재확인) |
| AUTH-07 | 1. 일반 회원가입 | 닉네임 중복 확인 | 가입 때 닉네임을 입력받지 않으므로 가입 단계에서는 닉네임 중복을 확인하지 않는다. 기본 닉네임의 중복 방지는 Member가 맡는다(MEM-01). 닉네임 변경 시 중복 확인은 MEM-04를 따른다. | Auth / Member | 확정(11/28 수정) |
| AUTH-08 | 1. 일반 회원가입 | 일반 가입 이메일 인증 | 일반 회원가입은 이메일 인증을 완료한 뒤 나머지 가입 정보를 입력한다. | Auth | 확정 |
| AUTH-09 | 1. 일반 회원가입 | 이메일 인증번호 발송 | 필수 약관 동의 후 인증번호 받기를 요청하면, 같은 요청 안에서 이메일 중복을 확인한 다음 가입용 인증번호를 발송한다. | Auth / Notification | 확정 |
| AUTH-10 | 1. 일반 회원가입 | 휴대전화 인증번호 발송 | 휴대전화 SMS 인증은 제공하지 않는다(외국인 손님 대응 부담으로 범위에서 제외, 후속 도입 계획 없음). 일반 회원가입에는 이메일 인증만 적용한다. | Auth / Notification | 확정(11/28 수정) |
| AUTH-11 | 1. 일반 회원가입 | 인증번호 확인 | 사용자가 입력한 인증번호가 발급한 인증번호와 일치하는지 검사한다. | Auth | 확정 |
| AUTH-12 | 1. 일반 회원가입 | 인증번호 유효기간 | 이메일 인증번호는 발급 후 5분 동안 유효하다. 인증에 성공하면 발급하는 가입 증빙(verificationToken)은 발급 후 30분 동안 유효하며 한 번만 사용할 수 있다. | Auth | 확정(11/29 수정) |
| AUTH-13 | 1. 일반 회원가입 | 인증 완료 검증 | 가입 제출 시 인증 증빙의 유효기간과 사용 여부를 검증하고 인증된 이메일이 가입 이메일과 일치하는지 확인한다. 계정 생성 성공 후 인증 증빙을 사용 처리한다. | Auth | 확정 |
| AUTH-14 | 1. 일반 회원가입 | 회원가입 입력값 검증 | 필수값 누락, 이메일 형식, 휴대전화 번호 형식(AUTH-95), 비밀번호 확인 일치, 이메일 중복 여부(AUTH-05)를 서버에서 검증한다. 휴대전화 번호 중복은 검사하지 않는다(AUTH-06). 이름은 국가별 이름 규칙(AUTH-96)으로 검증한다. 이름 저장은 Member가 하지만 검증은 Auth가 가입 성공(201) 응답 전에 수행한다. | Auth / Member | 확정(11/29 수정) |
| AUTH-95 | 1. 일반 회원가입 | 휴대전화 번호 형식 | 국내 휴대전화 번호만 받으며 국가번호(+82)는 붙이지 않는다. 화면에서는 010-1234-5678처럼 하이픈을 넣어 입력·표시하고, 01012345678처럼 하이픈 없이 입력해도 받는다. 서버는 하이픈과 공백을 제거한 뒤 01X로 시작하는 숫자 10\~11자리(정규식 ^01\[016789\]\[0-9\]{7,8}$)인지 검증하고, 숫자만 저장한다(예: 01012345678). 조회 API도 숫자만 돌려주며 하이픈은 프론트가 붙여 표시한다. 형식만 검증하고 실제 소유 여부는 확인하지 않는다. | Auth / Frontend | 확정(11/30 수정) |
| AUTH-96 | 1. 일반 회원가입 | 이름 입력 규칙 | 가입 시 선택한 국가에 따라 두 가지 규칙을 적용한다. 공통: 공백만으로 입력할 수 없고 최대 100자이며 숫자와 이모지를 금지한다. 대한민국: 한글 음절만 허용한다(김민수 허용, 김 민수·김-민수 거부). 그 외 국가: 한글 음절·자모를 금지하고, 그 외 언어의 문자와 결합 부호, 이름 내부 공백, 지정 기호(- ' ’ .)를 허용한다(José, 王小明, Jean-Luc 허용). 프론트, Auth 가입 API, Member 이름 수정(MEM-03)에서 같은 규칙을 쓰며 서버 검증 코드는 공통 모듈 하나로 둔다. 국가 코드는 선택 항목이며(AUTH-03), 국가를 선택하지 않았으면 공통 규칙만 적용한다. | Frontend / Auth / Member | 확정(11/30 수정) |
| AUTH-15 | 1. 일반 회원가입 | 비밀번호 보안 | 비밀번호는 8\~64자(코드 포인트 기준)이며 영문 대문자·소문자·숫자·특수문자(!@#$%^&amp;\*) 네 종류 중 세 종류 이상을 포함해야 한다. 지정 특수문자 외의 문자는 허용하되 종류로 세지 않는다. BCrypt로 해시하여 저장하며, BCrypt 입력 제한에 맞춰 UTF-8 기준 72바이트를 넘을 수 없다. | Auth | 확정(11/29 수정) |
| AUTH-16 | 1. 일반 회원가입 | 필수 약관 동의 | 이메일 인증 전에 필수 이용약관에 동의해야 한다. 서버는 가입 제출 시 동의를 확인하고 동의 시각을 저장한다. | Auth | 확정 |
| AUTH-17 | 1. 일반 회원가입 | 일반 회원 계정 생성 | 검증 후 Auth 계정을 PENDING\_REGISTRATION으로 저장하고, 같은 트랜잭션에서 outbox에 ProfileCreationRequested 이벤트를 기록한 뒤 가입 성공(201)을 반환한다. Member가 발행한 ProfileCreated를 받으면 계정을 ACTIVE로 전환한다. PENDING\_REGISTRATION 계정도 로그인할 수 있다(AUTH-25). | Auth | 확정(11/28 수정) |
| AUTH-18 | 1. 일반 회원가입 | 회원 프로필 생성 연계 | Auth 계정 생성과 함께 Kafka 이벤트 ProfileCreationRequested(eventId, userUuid, name, countryCode(선택, 없으면 null))로 Member에 일반 회원 프로필 생성을 요청한다. 동기 HTTP 호출은 사용하지 않는다. | Auth / Member | 확정(11/30 수정) |
| AUTH-19 | 1. 일반 회원가입 | 회원가입 데이터 정합성 | 프로필 생성은 비동기로 처리하고 아래 규칙으로 최종 일치시킨다. ① 계정 저장과 이벤트 기록은 한 트랜잭션 ② 발행 실패 시 간격을 늘려 재시도하고 10회 초과 시 FAILED 기록·알림 ③ Member는 eventId로 중복을 막고, 이미 프로필이 있으면 성공으로 보고 ProfileCreated를 다시 발행 ④ Auth는 PENDING\_REGISTRATION일 때만 ACTIVE로 전환하고 이미 ACTIVE이거나 탈퇴한 계정이면 무시 ⑤ 10분 넘게 PENDING\_REGISTRATION인 계정은 이벤트를 다시 발행하고 24시간을 넘으면 관리자에게 알림 ⑥ 로그인 후 예약·결제가 생길 수 있으므로 PENDING\_REGISTRATION 계정을 자동 삭제하지 않는다. | Auth / Member | 확정(11/28 수정) |
| AUTH-20 | 1. 일반 회원가입 | 마케팅 수신 동의 | 이메일·SMS 마케팅 수신 동의는 선택 항목이며, 동의하지 않아도 회원가입할 수 있다. | Auth | 확정. SMS 동의는 저장만 하고 현재 SMS 발송은 없음(결정 8, 향후 도입 대비) |
| AUTH-21 | 2. 로그인·로그아웃·JWT 인증 | 일반 회원 로그인 | 일반 회원은 이메일과 비밀번호로 로그인한다. userAccounts.emailActive로 계정을 조회한다. | Auth | 확정 |
| AUTH-22 | 2. 로그인·로그아웃·JWT 인증 | 사찰 운영자 로그인 | 사찰 운영자는 별도 운영자 로그인 화면에서 이메일과 비밀번호로 로그인한다. operatorAccounts에서 이메일로 계정을 조회한다. | Auth | 확정 |
| AUTH-23 | 2. 로그인·로그아웃·JWT 인증 | 플랫폼 관리자 로그인 | 플랫폼 관리자는 별도 관리자 로그인 화면에서 이메일과 비밀번호로 로그인한다. admins에서 계정 정보를 조회한다. | Auth | 확정 |
| AUTH-24 | 2. 로그인·로그아웃·JWT 인증 | 비밀번호 검증 | 입력한 비밀번호와 저장된 비밀번호 해시를 비교하여 로그인 가능 여부를 판단한다. | Auth | 확정 |
| AUTH-25 | 2. 로그인·로그아웃·JWT 인증 | 계정 상태 검증 | 로그인 시 계정 상태를 확인한다. ACTIVE와 PENDING\_REGISTRATION 계정은 로그인할 수 있으며 INACTIVE·SUSPENDED 계정은 접근을 제한한다. PENDING\_REGISTRATION 계정은 프로필이 필요한 기능(내 정보 조회·수정, 커뮤니티 글·댓글·후기 작성)에서만 '가입 처리 중' 안내를 받고, 예약·결제·즐겨찾기 등 나머지 기능은 이용할 수 있다. 탈퇴 유예 계정은 AUTH-77을 적용한다. | Auth | 확정(11/28 수정) |
| AUTH-26 | 2. 로그인·로그아웃·JWT 인증 | 로그인 실패 안내 | 이메일 또는 비밀번호가 일치하지 않으면 계정 존재 여부를 구분할 수 없는 동일한 오류 메시지를 반환한다. | Auth | 확정 |
| AUTH-27 | 2. 로그인·로그아웃·JWT 인증 | 로그인 실패 횟수 관리 | Redis를 이용하여 동일 계정에 대한 로그인 인증 실패 횟수를 기록한다. | Auth | 확정 |
| AUTH-28 | 2. 로그인·로그아웃·JWT 인증 | 로그인 요청 제한 | 로그인 인증이 5회 실패하면 해당 계정의 로그인 요청을 5분간 제한한다. 계정 기준 제한과 함께 IP 기준 요청 제한도 적용해 다른 사람이 일부러 계정을 잠그는 것을 줄인다(임계값 별도 결정). | Auth | 확정(11/29 수정) |
| AUTH-29 | 2. 로그인·로그아웃·JWT 인증 | 로그인 제한 자동 해제 | 제한 시간이 경과하면 별도 관리자 조치 없이 로그인 제한을 자동 해제한다. | Auth | 확정 |
| AUTH-30 | 2. 로그인·로그아웃·JWT 인증 | Access Token 발급 | 로그인에 성공하면 사용자 식별 정보와 계정 유형을 포함한 JWT Access Token을 발급한다. | Auth | 확정 |
| AUTH-31 | 2. 로그인·로그아웃·JWT 인증 | Refresh Token 발급 | Access Token 재발급을 위한 Refresh Token을 발급한다. | Auth | 확정 |
| AUTH-32 | 2. 로그인·로그아웃·JWT 인증 | JWT 기본 클레임 | JWT에는 iss, iat, exp, sub, accountType, jti, sid를 포함한다. sub에는 계정 UUID를, sid에는 브라우저 로그인 세션 ID를 사용한다. sid는 만료 전 토큰 차단(AUTH-39·43·69·74)에 쓴다. sid는 로그인할 때 만들고 토큰을 재발급해도 유지한다. | Auth | 확정(11/29) |
| AUTH-33 | 2. 로그인·로그아웃·JWT 인증 | 계정 유형 구분 | JWT의 accountType으로 USER / OPERATOR / ADMIN을 구분한다. 사찰 운영자 역할은 OWNER / MANAGER / STAFF / TRAINEE(MEM-19), 플랫폼 관리자 역할은 admins.role의 ADMIN / SUPER\_ADMIN이며, 관리자는 두 역할 모두 JWT accountType이 ADMIN이다. 지금은 ADMIN과 SUPER\_ADMIN의 권한 차이가 없으며 역할 값만 저장해 둔다. | Auth | 확정(11/29 수정) |
| AUTH-34 | 2. 로그인·로그아웃·JWT 인증 | JWT 권한 정보 제외 | 사찰 운영자의 역할, 소속 사찰 UUID, 세부 권한은 JWT에 저장하지 않는다. 현재 역할과 권한은 Member Service에서 확인한다. | Auth / Member | 확정 |
| AUTH-35 | 2. 로그인·로그아웃·JWT 인증 | JWT 유효성 검증 | Gateway는 Authorization: Bearer 헤더의 JWT 서명(AUTH-41)과 만료를 검증하고, Redis에서 세션 폐기(auth:revoked-sid:{sid})와 계정 차단(auth:blocked-account:{uuid}) 여부를 확인한다. | Gateway | 확정(11/29 수정) |
| AUTH-36 | 2. 로그인·로그아웃·JWT 인증 | 인증 헤더 재설정 | Gateway는 클라이언트가 전달한 X-User-Id, X-Account-Type 헤더를 제거하고 JWT로 검증한 정보로 다시 설정한다. 검증한 정보로 Gateway가 서명한 내부 토큰(X-Internal-Token, 유효 60초, AUTH-100 형식으로 iss=gateway)을 함께 전달하고, 업무 서비스는 내부 토큰 서명이 맞을 때만 두 헤더를 신뢰한다. Authorization 헤더는 하위 서비스로 전달하지 않는다. /internal/\*\* 경로는 Gateway에서 외부 요청을 막는다. | Gateway | 확정(11/29 수정) |
| AUTH-37 | 2. 로그인·로그아웃·JWT 인증 | 토큰 재발급 | 유효한 Refresh Token을 확인한 후 새 Access Token과 새 Refresh Token을 함께 발급하고 기존 Refresh Token은 무효화한다(회전). 이미 사용한 Refresh Token이 다시 오면 탈취로 보고 그 세션(sid)을 차단한다. Refresh Token은 최초 로그인 시점부터 최대 30일까지만 재발급할 수 있다. | Auth | 확정(11/29 수정) |
| AUTH-38 | 2. 로그인·로그아웃·JWT 인증 | 로그아웃 | 로그아웃 요청 본문의 refreshToken으로 세션을 찾아 그 Refresh Token을 폐기하고, 세션(sid)을 Access Token 만료 시각까지 Redis에 폐기 등록해 남은 Access Token도 쓸 수 없게 한다. access가 만료됐거나 refreshToken이 이미 폐기됐어도 204로 응답한다(멱등). 프론트는 응답과 상관없이 저장한 토큰을 지운다. | Auth | 확정(11/29 수정) |
| AUTH-39 | 2. 로그인·로그아웃·JWT 인증 | 삭제·정지 계정 접근 차단 | 삭제되거나 정지된 계정은 기존 Access Token의 유효기간이 남아 있어도 보호된 업무 API를 이용할 수 없도록 한다. 정지·삭제 시 Auth가 auth:blocked-account:{uuid}를 등록하고 Gateway가 확인한다(AUTH-35). | Auth / 관련 서비스 | 확정(11/29 수정) |
| AUTH-40 | 2. 로그인·로그아웃·JWT 인증 | 토큰 만료 시간 | Access Token의 유효기간은 15분, Refresh Token의 유효기간은 14일로 설정한다. | Auth | 확정 |
| AUTH-41 | 2. 로그인·로그아웃·JWT 인증 | JWT 서명 방식 | JWT는 RS256으로 서명한다. Auth만 개인키를 갖고 Gateway는 공개키로 검증한다. 공개키는 config-repo에 올려 Config Server로 Gateway에 배포하고, 개인키는 Auth의 secret(환경변수)으로만 둔다. JWT 헤더에 kid(키 이름)를 넣는다. | Auth / Infra | 확정(11/29 수정) |
| AUTH-42 | 2. 로그인·로그아웃·JWT 인증 | 토큰 저장·전달 | 로그인·재발급 응답 본문으로 accessToken, refreshToken, expiresIn(초)을 전달한다. 프론트는 두 토큰을 localStorage에 보관하고, API 요청마다 Authorization: Bearer {accessToken} 헤더로 보낸다. 쿠키로 토큰을 주고받지 않는다. 재발급·로그아웃은 요청 본문에 refreshToken을 넣는다. | Frontend / Auth | 확정(11/29 수정) |
| AUTH-43 | 2. 로그인·로그아웃·JWT 인증 | 다중 브라우저 로그인 | 여러 브라우저의 동시 로그인을 허용한다. 로그아웃은 요청한 현재 브라우저의 세션에만 적용하며 다른 브라우저의 로그인은 유지한다. | Auth / Frontend | 확정 |
| AUTH-97 | 2. 로그인·로그아웃·JWT 인증 | CORS·XSS 정책(CSRF 미적용) | 쿠키로 인증하지 않으므로 CSRF 검증은 하지 않는다(Authorization 헤더는 브라우저가 자동으로 붙이지 않음). 프론트와 API가 다른 주소에서 서비스될 수 있으므로 Gateway에 CORS를 설정한다: 허용 Origin은 우리 프론트 주소만 정확히 적고(\* 또는 받은 Origin을 그대로 허용하는 설정 금지), 허용 헤더는 Authorization·Content-Type, 쿠키를 쓰지 않으므로 allowCredentials는 끈다. 토큰을 localStorage에 두므로 프론트는 XSS 방어를 지킨다: 사용자 입력은 텍스트로만 렌더링하고 dangerouslySetInnerHTML을 쓰지 않으며, HTML이 꼭 필요하면 DOMPurify로 소독하고, 사용자가 입력한 링크는 http·https만 허용한다. 상태를 바꾸는 API는 GET으로 만들지 않는다. | Gateway / Frontend | 확정(11/29 수정) |
| AUTH-98 | 2. 로그인·로그아웃·JWT 인증 | 토큰 만료 시 재시도 규칙 | 보호 API가 401을 반환하면 프론트는 저장한 refreshToken으로 재발급(/auth/token/refresh)을 한 번 호출해 새 토큰을 저장하고, 성공하면 원래 요청을 한 번만 다시 보낸다. 재발급 요청 자체가 401이면 로그인 화면으로 이동한다. 동시에 여러 요청이 401을 받아도 재발급은 하나만 보내고 나머지는 그 결과를 기다린다. 403(권한 없음 등)에는 재발급하지 않는다. 401은 만료와 미로그인을 구분하지 않는다. 로그인·재발급·로그아웃 API(/auth/login, /auth/operators/login, /auth/admins/login, /auth/token/refresh, /auth/logout)의 401은 재시도하지 않는다. | Frontend / Auth | 확정(11/29 수정) |
| AUTH-99 | 2. 로그인·로그아웃·JWT 인증 | 실패 응답 형식 | 모든 일반 JSON 응답은 팀 컨벤션(nirvana-conventions 07-api 7.2)의 공통 Wrapper ApiResponse&lt;T&gt;(success, data, error)를 따른다. 실패하면 error에 code, message, traceId를 담고(traceId를 구할 수 없으면 null), 필드 검증 실패(VALIDATION\_FAILED)만 error.details\[{field, reason}\]를 추가한다. 204와 파일 응답은 Wrapper를 쓰지 않는다. code 이름과 HTTP 상태는 '에러 코드' 시트를 따르며, 공통 코드는 다른 서비스(community·media)와 같은 이름을 쓴다. 프론트는 error.code로 분기하고 화면 문구를 정한다. | Auth / Member / Gateway / Frontend | 확정(11/29 팀 확정) |
| AUTH-100 | 2. 로그인·로그아웃·JWT 인증 | 서비스 간 인증 | /internal/\*\* 호출은 부르는 서비스가 자기 개인키(RS256)로 서명한 서비스 토큰을 X-Internal-Token 헤더로 보낸다. 클레임은 iss(부르는 서비스의 Eureka 등록 이름, 예: member-service), aud(받는 서비스의 Eureka 등록 이름), iat, exp(60초), jti이며, 사용자를 대신해 호출할 때는 sub(사용자·운영자 UUID)를 넣는다. 받는 서비스는 iss별 공개키로 서명을 확인하고, aud가 자기 이름인지, API별 허용 목록에 그 iss가 있는지 확인한다(서명 오류 401 INVALID\_INTERNAL\_TOKEN, 허용 목록 밖 403 FORBIDDEN). Gateway도 iss=gateway인 서명자로 같은 형식을 쓴다(AUTH-36). 서비스별 공개키는 config-repo에 등록해 Config Server로 배포하고, 개인키는 각 서비스 secret(환경변수)으로만 둔다(config-repo에 개인키를 올리지 않는다). 토큰 헤더에 kid를 넣으며, 만료 없는 고정 토큰(X-Member-Service-Token 등)은 쓰지 않는다. 허용 목록: POST·DELETE /internal/operators/staff = member-service, DELETE /internal/profiles/{userUuid} = auth-service, GET /internal/profiles/{userUuid}/nickname = community-service, GET /internal/operators/{operatorUuid}/membership = auth-service·program-temple-service·booking-payment-service, POST /internal/operator-authorizations/check = program-temple-service·booking-payment-service. | Auth / Member / Gateway / 관련 서비스 | 확정(11/29 추가). 허용 목록의 서비스 이름은 Eureka 등록 이름(auth-service, member-service 등)을 쓴다 |
| AUTH-101 | 2. 로그인·로그아웃·JWT 인증 | Gateway 라우팅 규칙 | 공개 API 경로는 /api/v1/{리소스}/... 형식(리소스 기준)이며 서비스 이름을 경로에 넣지 않는다. /api/v1/ 다음 첫 리소스 이름은 한 서비스만 가진다. 관리자 API는 /api/v1/admin/ 다음 첫 리소스 이름으로 서비스를 정한다. 서비스는 전체 경로를 그대로 매핑하고 Gateway는 StripPrefix를 쓰지 않는다. discovery.locator는 끄고(서비스 이름 경로로 /internal/\*\*이 열리는 것을 막음) 라우트를 직접 나열한다. /internal/\*\*은 라우트를 만들지 않는다. 첫 리소스 이름 등록표(겹치지 않게 미리 정함): auth-service = auth / member-service = profiles, favorites, temple-staff / community-service = boards, posts, comments, admin/boards / booking-payment-service = bookings, payments, admin/payments, admin/payment-refunds / program-temple-service = temples, programs(담당 확인) / media-service = media(담당 확인). 새 첫 리소스 이름이 필요하면 이 표에 먼저 올리고 Gateway 담당에게 알린다. 이미 있는 이름은 쓸 수 없고, 다른 서비스 리소스 밑에 경로를 붙이지 않는다(예: 사찰 직원은 /temples/{uuid}/staff가 아니라 /temple-staff/{uuid}). Payment API의 /webhooks/toss는 /payments/webhooks/toss로 옮기는 것을 제안한다. | Gateway / 전체 서비스 | 확정(11/29 추가). program-temple·media 리소스 이름은 각 담당과 확인. 컨벤션 07 7.1·13 갱신 필요 |
| AUTH-102 | 2. 로그인·로그아웃·JWT 인증 | 이벤트 공통 형식 | 모든 Kafka 이벤트는 공통 envelope {eventId, eventType, schemaVersion, occurredAt, producer, traceparent, payload}로 보낸다. 이벤트별 데이터는 payload에만 넣는다. 소비자는 eventId로 중복을 걸러내고(processedEvents), schemaVersion으로 payload 해석 방식을 고르며, traceparent로 로그 추적을 잇는다. schemaVersion은 1부터 시작해 payload 형식이 호환되지 않게 바뀔 때 올린다. outboxEvents의 eventId·eventType·payload를 그대로 사용한다. | 전체 서비스 | 확정(11/29 추가). 컨벤션 09 9.3 반영 제안 |
| AUTH-44 | 3. 소셜 로그인 | 카카오 로그인 | 일반 회원은 카카오 OAuth를 이용하여 로그인하거나 신규 가입할 수 있다. | Auth | 확정 |
| AUTH-45 | 3. 소셜 로그인 | 네이버 로그인 | 일반 회원은 네이버 OAuth를 이용하여 로그인하거나 신규 가입할 수 있다. | Auth | 확정 |
| AUTH-46 | 3. 소셜 로그인 | 구글 로그인 | 일반 회원은 구글 OAuth를 이용하여 로그인하거나 신규 가입할 수 있다. | Auth | 확정 |
| AUTH-47 | 3. 소셜 로그인 | 소셜 회원 식별 | provider와 providerUserId를 조합하여 이미 연결된 NIRVANA 계정을 조회한다. | Auth | 확정 |
| AUTH-48 | 3. 소셜 로그인 | 소셜 신규 회원가입 | 연결된 회원이 없는 경우 추가 회원정보 입력 및 필수 인증 과정을 거쳐 신규 계정을 생성한다. | Auth / Member | 확정 |
| AUTH-49 | 3. 소셜 로그인 | 소셜 계정 고유성 | 동일 제공자 회원번호가 여러 회원 계정에 연결되지 않도록 하며, 한 회원은 동일 제공자 계정을 하나만 연결할 수 있다. | Auth | 확정 |
| AUTH-50 | 3. 소셜 로그인 | 기존 회원 소셜 연결 | 기존 회원은 NIRVANA 계정 재인증과 소셜 OAuth 인증을 모두 완료한 경우에만 소셜 계정을 연결할 수 있다. | Auth | 확정 |
| AUTH-51 | 3. 소셜 로그인 | 소셜 계정 자동 연결 금지 | 이메일 또는 휴대전화 번호가 일치한다는 이유만으로 기존 계정에 소셜 계정을 자동 연결하지 않는다. | Auth | 확정 |
| AUTH-52 | 3. 소셜 로그인 | 계정 자동 병합 금지 | 서로 독립적으로 생성된 회원 계정을 자동으로 병합하지 않는다. | Auth | 확정 |
| AUTH-53 | 3. 소셜 로그인 | 복수 소셜 제공자 연결 | 하나의 일반 회원 계정에 카카오·네이버·구글 등 서로 다른 제공자를 연결할 수 있다. | Auth | 확정 |
| AUTH-54 | 3. 소셜 로그인 | 소셜 전용 비밀번호 | 소셜 로그인만 사용하는 회원은 userAccounts.password를 NULL로 저장할 수 있다. | Auth | 확정 |
| AUTH-55 | 3. 소셜 로그인 | 소셜 로그인 대상 제한 | 사찰 운영자와 플랫폼 관리자는 소셜 로그인을 사용할 수 없다. | Auth | 확정 |
| AUTH-56 | 3. 소셜 로그인 | 소셜 신규 가입 인증 | OAuth 인증 완료 후 제공자가 인증된 이메일을 전달하면 그 이메일을 자동 입력하고 별도 이메일 인증을 생략한다. 제공자가 이메일을 주지 않았거나 인증되지 않은 이메일이면 사용자가 입력한 이메일로 인증번호 확인(AUTH-11\~13)을 거친다. SMS 인증은 하지 않는다. | Auth | 확정(11/28 수정) |
| AUTH-94 | 3. 소셜 로그인 | 소셜 가입 이메일 중복 안내 | 소셜 가입에 쓸 이메일이 이미 다른 계정에서 사용 중이면 가입을 거절하고, 기존 계정으로 로그인한 뒤 내 정보에서 소셜 계정을 연결(AUTH-50)하도록 안내한다. 자동 연결·병합은 하지 않는다(AUTH-51·52). | Auth / Frontend | 확정(11/28 추가) |
| AUTH-57 | 3. 소셜 로그인 | 소셜 전용 계정의 로그인 수단 | 소셜 전용 계정은 연결된 소셜 제공자로 로그인하며 비밀번호는 NULL로 저장한다. 비밀번호 신규 설정을 통한 일반 로그인 전환은 제외한다. | Auth | 확정 |
| AUTH-58 | 3. 소셜 로그인 | 소셜 계정 연결 해제 | 다른 로그인 수단이 존재하고 재인증을 완료한 경우 소셜 계정 연결을 해제할 수 있다. | Auth | 후순위 |
| AUTH-59 | 4. OWNER 및 직원 계정 | OWNER 회원가입 | OWNER 신청자는 운영자 전용 화면에서 로그인 이메일과 비밀번호, 사업자 정보를 입력한다. 외부 API 자동 검증 성공 시 기존 가입 절차를 진행하고, 수동 심사 대상은 AUTH-61에 따라 처리한다. | Auth / Frontend / Temple | 확정 |
| AUTH-60 | 4. OWNER 및 직원 계정 | 사업자 자동 검증 | OWNER 계정 생성 전 Temple Service를 통해 사업자 정보를 외부 API로 검증한다. | Auth / Temple | 확정 |
| AUTH-61 | 4. OWNER 및 직원 계정 | 사업자 검증 실패 처리 | 정보 불일치와 API 장애·검증 불가를 구분해 기록한다. 고유번호 단체와 외부 API 장애 건은 Temple의 수동 심사로 연계한다(TEM-B-006·07). 정보 불일치 건은 수동 심사 대상이 아니다. 가입 실패로 응답하고 정보를 다시 입력하게 한다(11/23). 수동 심사 대상은 승인 전까지 가입을 완료하지 않는다. | Auth / Temple | 확정 |
| AUTH-62 | 4. OWNER 및 직원 계정 | OWNER 계정 생성 | 사업자 자동 검증 성공 시 기존처럼 operatorAccounts에 계정을 생성한다. 수동 심사 대상은 플랫폼 최고 관리자 수동 승인 완료 후에만 가입 완료 및 운영자 계정 사용을 허용한다. 심사 신청 시 operatorAccounts에 PENDING\_APPROVAL 계정을 생성하고 로그인을 제한한다. Auth는 BusinessApproved 이벤트를 처리해 ACTIVE로 전환한다. BusinessRejected 이벤트를 받으면 PENDING\_APPROVAL 운영자 계정을 Hard Delete하고 반려 알림을 요청한다. 같은 이메일로 다시 신청할 수 있다. | Auth / Temple | 확정(11/28 수정) |
| AUTH-63 | 4. OWNER 및 직원 계정 | 사업자 검증·심사 이력 연계 | 자동 검증 성공 건의 기록은 Temple의 businessVerifications에 연계한다. 수동 심사를 진행한 건은 승인 신청, 승인·반려 결과 및 처리 이력을 별도로 관리하도록 Temple과 연계한다. 수동 승인 건을 자동 검증 성공으로 표시하지 않는다. | Auth / Temple | 확정(저장 테이블 설계 별도 협의) |
| AUTH-64 | 4. OWNER 및 직원 계정 | 승인·사찰 등록 전 접근 제한 | 수동 심사 중인 OWNER 신청자는 관리자 승인 이전에 사찰 운영 API를 사용할 수 없다. 자동 검증 성공 또는 수동 승인 완료 후에도 사찰 등록·소속 정보가 생성되기 전에는 운영 API를 제한한다. | Auth / Member / Temple | 확정 |
| AUTH-65 | 4. OWNER 및 직원 계정 | 직원 계정 생성 | OWNER가 직원 생성을 요청하면 operatorAccounts에 신규 운영자 계정을 생성한다. | Auth / Member | 확정 |
| AUTH-66 | 4. OWNER 및 직원 계정 | 직원 계정 필수 정보 | 직원 계정 생성 시 운영자 로그인 이메일과 초기 비밀번호를 필수로 입력한다. 운영자 계정 내 이메일 중복을 방지한다. 휴대전화와 닉네임은 요구하지 않는다. | Auth | 확정 |
| AUTH-67 | 4. OWNER 및 직원 계정 | 직원 최초 로그인 | 직원은 OWNER가 지정한 초기 비밀번호로 로그인할 수 있으며 최초 로그인 시 비밀번호 변경을 강제하지 않는다. | Auth | 확정 |
| AUTH-68 | 4. OWNER 및 직원 계정 | 직원 계정 삭제 | OWNER가 직원을 소속 해제하면 해당 직원의 operatorAccounts 계정을 Hard Delete한다. | Auth / Member | 확정 |
| AUTH-69 | 4. OWNER 및 직원 계정 | 삭제 계정 접근 차단 | 삭제된 직원 계정은 로그인 및 토큰 재발급이 불가능하며 기존 권한으로 사찰 운영 API를 이용할 수 없다. | Auth / Member | 확정 |
| AUTH-70 | 4. OWNER 및 직원 계정 | 직원 비밀번호 초기화 | OWNER가 본인 사찰에 소속된 직원의 새 비밀번호를 설정하여 초기화한다. Member에서 현재 OWNER 권한과 대상 직원의 소속을 확인한 후 Auth에서 비밀번호 정책을 검증하고 해시를 변경한다. | Auth / Member | 확정 |
| AUTH-71 | 5. 일반 회원 계정정보 및 탈퇴 | 계정 정보 조회 | 로그인한 일반 회원은 자신의 이메일, 휴대전화 번호 등 계정 정보를 조회할 수 있다. | Auth | 확정 |
| AUTH-72 | 5. 일반 회원 계정정보 및 탈퇴 | 이메일 변경 | 사용자는 새로운 이메일 인증을 완료한 뒤 로그인 이메일을 변경할 수 있다. 변경 전 중복 여부를 검증한다. | Auth | 확정 |
| AUTH-73 | 5. 일반 회원 계정정보 및 탈퇴 | 휴대전화 변경 | 사용자는 새 휴대전화 번호를 입력해 등록 번호를 바로 변경할 수 있다. 인증과 중복 검사는 하지 않고 형식만 검증한다(AUTH-95). | Auth | 확정(11/29 재확인) |
| AUTH-74 | 5. 일반 회원 계정정보 및 탈퇴 | 비밀번호 변경 | 현재 비밀번호를 검증한 후 정책에 적합한 새 비밀번호로 변경한다. 변경을 요청한 현재 브라우저의 로그인은 유지하고 나머지 브라우저의 로그인 세션은 종료한다. 종료된 세션은 기존 Access Token 및 Refresh Token으로 접근하거나 재발급할 수 없다. 소셜 전용 회원의 비밀번호 신규 설정은 제공하지 않는다. | Auth | 확정 |
| AUTH-75 | 5. 일반 회원 계정정보 및 탈퇴 | 일반 회원 탈퇴 신청 | 사용자는 회원 탈퇴를 신청할 수 있으며 계정 상태를 WITHDRAWN\_PENDING으로 변경한다. | Auth | 확정 |
| AUTH-76 | 5. 일반 회원 계정정보 및 탈퇴 | 탈퇴 유예기간 | 회원 탈퇴 신청 시점부터 7일의 유예기간을 적용한다. | Auth | 확정 |
| AUTH-77 | 5. 일반 회원 계정정보 및 탈퇴 | 탈퇴 유예 중 기능 제한 | 탈퇴 유예기간에는 로그인 및 탈퇴 취소만 허용한다. 신규 예약·프로필 수정·커뮤니티 활동 등 다른 서비스 기능은 사용할 수 없다. 탈퇴 신청 시 Auth가 auth:withdrawal-pending:{uuid}를 등록하고, Gateway는 로그인·로그아웃·재발급·내 계정 조회·탈퇴 취소만 통과시키며 나머지 보호 API에는 403 ACCOUNT\_WITHDRAWAL\_PENDING을 반환한다. | Auth / 관련 서비스 | 확정(11/29 수정) |
| AUTH-78 | 5. 일반 회원 계정정보 및 탈퇴 | 탈퇴 취소 | 사용자가 유예기간 안에 탈퇴를 취소하면 계정 상태를 ACTIVE로 복구한다. | Auth | 확정 |
| AUTH-79 | 5. 일반 회원 계정정보 및 탈퇴 | 예약·환불 상태 확인 | 탈퇴 완료 전에 진행 중인 예약과 끝나지 않은 환불(접수·계좌 입력 대기·처리 중·결과 불명·실패)이 있는지 Booking의 탈퇴 가능 여부 조회(BK-50)로 확인한다. 실패한 환불도 돈이 돌아가지 않은 상태이므로 끝나지 않은 환불로 본다. Booking과 Payment는 별도 스키마에서 각 상태를 소유한다. | Auth / Booking / Payment | 제안(11/28) |
| AUTH-80 | 5. 일반 회원 계정정보 및 탈퇴 | 탈퇴 완료 보류 | 탈퇴 유예기간이 종료되더라도 필수 예약·환불 처리가 완료되지 않았다면 탈퇴 완료를 보류한다. | Auth | 확정 |
| AUTH-81 | 5. 일반 회원 계정정보 및 탈퇴 | 탈퇴 완료 처리 | 유예기간이 종료되고 필요한 거래 정리가 완료되면 계정 상태를 WITHDRAWN으로 변경한다. | Auth | 확정 |
| AUTH-82 | 5. 일반 회원 계정정보 및 탈퇴 | 개인정보 익명화 | 탈퇴 완료 시 이메일·휴대전화 등 개인정보를 익명화하고 비밀번호 해시를 제거한다. 마케팅 수신 동의는 모두 거부로 바꾸고 MarketingConsentChanged를 발행해 알림 서비스의 사본도 정리한다. | Auth | 제안(11/28) |
| AUTH-83 | 5. 일반 회원 계정정보 및 탈퇴 | 계정 식별자 유지 | 탈퇴 완료 후에도 내부 ID, 사용자 UUID 및 탈퇴 상태는 유지하여 기존 예약·결제 내역과 연결할 수 있도록 한다. | Auth | 확정 |
| AUTH-84 | 5. 일반 회원 계정정보 및 탈퇴 | 소셜 계정 연결 삭제 | 탈퇴 완료 시 해당 회원의 userSocialAccounts 연결 정보를 Hard Delete한다. | Auth | 확정 |
| AUTH-85 | 5. 일반 회원 계정정보 및 탈퇴 | 탈퇴 후 식별정보 재사용 | 탈퇴 완료 및 개인정보 익명화 후 기존 이메일을 신규 가입에 다시 사용할 수 있다. 휴대전화 번호는 원래 중복을 막지 않으므로 제한이 없다. | Auth | 확정(11/29 재확인) |
| AUTH-86 | 5. 일반 회원 계정정보 및 탈퇴 | 회원 프로필 정리 연계 | 회원 탈퇴 완료 시 Member Service와 연계하여 프로필 개인정보를 익명화한다. | Auth / Member | 확정 |
| AUTH-87 | 5. 일반 회원 계정정보 및 탈퇴 | 로그인 이메일 찾기 | 로그인 이메일 찾기는 제공하지 않는다. 휴대전화를 인증하지 않아 이메일 외의 본인확인 수단이 없으므로, 이메일을 잊은 회원은 고객 문의로 안내한다. | Auth | 확정(11/29) |
| AUTH-88 | 5. 일반 회원 계정정보 및 탈퇴 | 비밀번호 재설정 | 비밀번호 재설정은 가입 이메일 인증으로 한다. 이메일로 받은 인증번호(발급 후 5분, 5회 실패 시 무효)를 확인하면 재설정 증빙(resetToken, 30분·1회용)을 발급하고, 새 비밀번호(AUTH-15)로 바꾼다. 계정 존재 여부를 알리지 않도록 발송 요청은 항상 204로 응답하고, 없는 계정·소셜 전용 계정에는 메일을 보내지 않는다. 재설정에 성공하면 그 계정의 모든 세션(sid)을 폐기한다. | Auth | 확정(11/29) |
| AUTH-89 | 6. 약관 및 마케팅 동의 | 필수 약관 동의 시각 저장 | 일반 회원가입 시 필수 약관 동의 시각을 userAccounts.requiredTermsAgreedAt에 저장한다. | Auth | 확정 |
| AUTH-90 | 6. 약관 및 마케팅 동의 | 마케팅 수신 동의 선택 | 일반 회원은 이메일·SMS 마케팅 수신 여부를 각각 선택할 수 있으며 동의하지 않아도 가입할 수 있다. | Auth | 확정. SMS 동의는 저장만 하고 현재 SMS 발송은 없음(결정 8, 향후 도입 대비) |
| AUTH-91 | 6. 약관 및 마케팅 동의 | 마케팅 동의 저장 | 이메일·SMS 동의 여부 및 마지막 동의 시각을 marketingConsents에 저장하고, 변경 시 알림 서비스의 발송용 사본을 갱신할 이벤트를 발행한다(NTF-052). | Auth | 확정. SMS 동의는 저장만 하고 현재 SMS 발송은 없음(결정 8, 향후 도입 대비) |
| AUTH-92 | 6. 약관 및 마케팅 동의 | 마케팅 동의 변경 | 회원은 이메일·SMS 마케팅 수신 동의를 각각 조회하고 변경할 수 있다. | Auth | 확정. SMS 동의는 저장만 하고 현재 SMS 발송은 없음(결정 8, 향후 도입 대비) |
