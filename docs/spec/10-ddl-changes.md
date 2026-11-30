# DDL 반영 필요

> 원본: `NIRVANA-Auth-Member-Payment-명세-2026-11-30-0947.xlsx`의 `DDL 반영 필요` 시트. 내용은 원본 그대로 옮겼고, 셀 색상 표시는 옮기지 않았다.

| 스키마 | 흐름 | 대상 | 현재 DDL | 변경 | 근거 |
|---|---|---|---|---|---|
| nirvana\_auth | 1. 가입 | userAccounts.phone | VARCHAR(20) '정규화한 휴대전화 번호' | VARCHAR(11)로 줄이고 주석을 '하이픈 없이 숫자만 저장한 국내 휴대전화 번호, 미인증 연락처'로 | 결정 32 / AUTH-95 |
| nirvana\_auth | 1. 가입 | userAccounts.phoneActive, UK\_userAccounts\_phoneActive | 탈퇴 전 휴대전화 번호 UNIQUE | 생성 컬럼과 UNIQUE 삭제(같은 번호 여러 계정 허용) | 결정 8 유지 / AUTH-06 |
| nirvana\_auth | 1. 가입 | userAccounts.status | PENDING\_REGISTRATION 포함 | 변경 없음(이미 반영). PENDING\_REGISTRATION 로그인 허용은 앱 규칙 | 결정 6 / AUTH-25 |
| nirvana\_auth | 1. 가입 | processedEvents 주석 | 'BusinessApproved, BusinessRejected 멱등 키' | ProfileCreated 추가 | 결정 6 |
| nirvana\_auth | 4. 운영자 심사 | operatorAccounts | PENDING\_APPROVAL 상태 | 변경 없음. 반려 시 행 Hard Delete는 앱 규칙(FK 없음 확인) | 결정 10 / AUTH-62 |
| nirvana\_auth | 6. 탈퇴 | userSocialAccounts.releasedAt | 탈퇴 시 releasedAt 채워 재가입 허용 | releasedAt 컬럼 삭제. 탈퇴 완료 시 userSocialAccounts 행을 Hard Delete(AUTH-84)하고 재가입은 AUTH-85로 허용 | 결정 16 / AUTH-84 |
| nirvana\_member | 1. 가입 | 헤더 주석 | 'ProfileCreated 발행은 아직 반영되지 않았다', 설계상 발행 목록에 ProfileCreated 없음 | ProfileCreated·UserProfileUpdated 발행으로 정리. 소비 이벤트명 TempleOpened → TempleUpserted로 통일 | 결정 6·11 |
| nirvana\_member | 2. 닉네임 변경 | userProfiles.version | 없음 | version INT NOT NULL DEFAULT 0 추가. UserProfileUpdated의 sourceVersion으로 사용(Community가 늦게 온 이벤트 무시) | 결정 11 / MEM-39 |
| nirvana\_member | 3. 즐겨찾기 모아보기 | favorites 인덱스 | UK(userUuid, targetType, targetUuid), IX(targetType, targetUuid) | IX\_favorites\_user\_type\_created(userUuid, targetType, createdAt) 추가. 탭별 최근 추가순 조회용 | 결정 11 / MEM-43\~44 |
| nirvana\_member | 1. 가입 | processedEvents 주석 | UserWithdrawn, TempleUpserted | ProfileCreationRequested 추가 | 결정 6 |
| nirvana\_member | 1. 가입 | userProfiles.countryCode | 현재 NULL 허용 여부 확인 필요 | NULL 허용(CHAR(2) NULL). NOT NULL로 돼 있으면 변경 | 결정 32 / AUTH-03·MEM-01 |
| nirvana\_payment | 0. 공통 | 헤더 주석 | '예약 스키마와 한 트랜잭션으로 묶지 않는다', Kafka 발행·소비(PaymentSucceeded, BookingCanceled 등) | 예약 취소·환불 접수는 한 트랜잭션(같은 MySQL) 예외 명시. Booking 연동은 내부 메서드. 발행은 알림 이벤트만 | 결정 1·5 |
| nirvana\_payment | 1. 결제 준비 | paymentTransactions.status | ENUM(PENDING, SUCCEEDED, FAILED, CANCELED) | ENUM(READY, WAITING\_DEPOSIT, UNKNOWN, SUCCEEDED, FAILED, CANCELED, EXPIRED, REQUESTED, WAITING\_ACCOUNT, PROCESSING) + transactionType별 허용값 CHECK | 결정 2 |
| nirvana\_payment | 1. 결제 준비 | paymentTransactions.idempotencyKey | 전역 UNIQUE | UNIQUE(bookingUuid, idempotencyKey) | 검토 제안 |
| nirvana\_payment | 1. 결제 준비 | paymentTransactions.expiresAt | 없음 | 결제 만료 시각 DATETIME NULL 추가(PAYMENT 행). PAY-01이 받는 값을 저장 | PAY-01 |
| nirvana\_payment | 1. 결제 준비 | paymentTransactions.userUuid | 없음 | CHAR(36) 추가. 예약 소유 확인·BK-50 탈퇴 판정용 | 검토 제안 |
| nirvana\_payment | 2. 승인 | paymentTransactions.portonePaymentId | VARCHAR(255) UNIQUE, 포트원 결제·취소 아이디 | orderId VARCHAR(64) UNIQUE(=paymentUuid, PAYMENT 행), paymentKey VARCHAR(200) NULL, 환불 행은 transactionKey VARCHAR(64) UNIQUE NULL로 교체 | PG 변경(토스) |
| nirvana\_payment | 2. 승인 | paymentTransactions.pgProvider | VARCHAR(30) NULL | 주석·기본값 TOSS\_PAYMENTS | PG 변경(토스) |
| nirvana\_payment | 2. 승인 | paymentTransactionHistories | 없음 | 새 테이블: transactionId, fromStatus, toStatus, pgStatus, failureCode, actorType, actorUuid, reason, createdAt | 검토 제안 |
| nirvana\_payment | 4. 가상계좌 발급 | virtualAccounts.secret | 없음 | VARCHAR(255) 암호화 저장 추가. 입금 웹훅 검증용(승인 응답에서만 받음) | PG 변경(토스) / VA-02 |
| nirvana\_payment | 4. 가상계좌 발급 | virtualAccounts 중복 발급 방지 | UK(paymentId)만 있음 | bookingUuid 컬럼 + 살아 있는 계좌 1개 UNIQUE(생성 컬럼) 추가 검토 | 검토 문서 1-4 |
| nirvana\_payment | 5. 입금 | paymentTransactions.needsReview, reviewReason | 없음 | BOOLEAN DEFAULT FALSE, VARCHAR(200) NULL 추가. 토스 입금 오류(DONE→WAITING\_FOR\_DEPOSIT) 시 관리자 확인 표시 | 결정 T1 / PAY-11 |
| nirvana\_payment | 7. 환불 | refundDetails.accountNumber | VARCHAR(50) 평문 | 암호문 저장용 VARCHAR(255)로 확장, 환불 완료 30일 뒤 NULL 처리 | 결정 3 / REF-08 |
| nirvana\_payment | 8. 웹훅 | pgWebhookReceipts | PK providerEventId('포트원 웹훅 식별자'), portonePaymentId | PK 주석을 '토스 eventId 또는 본문 SHA-256'으로, portonePaymentId → orderId, eventType 추가, 비동기 처리용 status(RECEIVED, PROCESSED, FAILED)·attemptCount·processedAt 추가 | PG 변경(토스) / PG-01·04 |
| nirvana\_booking | 참고 | 헤더 주석 | PaymentSucceeded, PaymentFailed, RefundSucceeded 소비 | Booking 담당에게 전달: Payment와는 내부 메서드·한 트랜잭션으로 바뀜 | 결정 1 |
