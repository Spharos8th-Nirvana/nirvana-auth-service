package com.nirvana.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.signup.OwnerSignupDocument;
import com.nirvana.auth.domain.OperatorAccount.Status;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import com.nirvana.auth.service.OperatorLoginService;
import com.nirvana.auth.service.OperatorSignupEmailVerificationService;
import com.nirvana.auth.domain.OwnerApplication;
import com.nirvana.auth.repository.OwnerApplicationRepository;
import java.util.List;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import com.nirvana.auth.service.OwnerSignupEvents;
import com.nirvana.auth.service.OwnerApplicationEventService;
import com.nirvana.auth.service.OwnerReviewResultService;
import com.nirvana.auth.service.OwnerSignupService;
import com.nirvana.auth.service.PasswordAuthenticator;
import com.nirvana.auth.service.SessionService;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

class OwnerSignupReviewFlowTest {
    private static final String EMAIL = "operator@example.invalid";
    private static final String PASSWORD = "Example123!";
    private static final UUID TOKEN = UUID.randomUUID();
    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final ProcessedEventRepository events = mock(ProcessedEventRepository.class);
    private final OwnerApplicationRepository applications = mock(OwnerApplicationRepository.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final SessionService sessions = mock(SessionService.class);
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder(4);
    private final EmailVerificationRedisRepository verificationStore = mock(EmailVerificationRedisRepository.class);
    private final OperatorSignupEmailVerificationService verification = new OperatorSignupEmailVerificationService(
            mock(JavaMailSender.class), "sender@example.invalid", verificationStore);
    private final OwnerSignupService signup = new OwnerSignupService(accounts, applications, passwords,
            mock(OwnerSignupEvents.class), verification, transactionManager);
    private final OperatorLoginService login = new OperatorLoginService(accounts,
            new PasswordAuthenticator(mock(LoginAttemptRedisRepository.class), passwords), sessions);
    private final OwnerReviewResultListener listener = new OwnerReviewResultListener(JsonMapper.builder().build(),
            new OwnerReviewResultService(accounts, applications, events, mock(ApplicationEventPublisher.class)));
    private final OwnerApplicationListener applicationListener = new OwnerApplicationListener(JsonMapper.builder().build(),
            new OwnerApplicationEventService(applications, accounts, mock(OwnerSignupEvents.class)));
    private OperatorAccount storedAccount;
    private OwnerApplication storedApplication;

    @BeforeEach
    void setUpAccountStore() {
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(applications.save(any(OwnerApplication.class))).thenAnswer(call -> {
            storedApplication = call.getArgument(0);
            return storedApplication;
        });
        when(verificationStore.reserveToken(eq(Purpose.OPERATOR_SIGNUP), eq(EMAIL), eq(TOKEN), any())).thenReturn(true);
        when(accounts.findByEmail(EMAIL)).thenAnswer(call -> Optional.ofNullable(storedAccount));
        when(accounts.findByEmailForSession(EMAIL)).thenAnswer(call -> Optional.ofNullable(storedAccount));
        when(accounts.saveAndFlush(any(OperatorAccount.class))).thenAnswer(call -> {
            storedAccount = call.getArgument(0);
            return storedAccount;
        });
    }

    @Test
    void approvedOperatorCanLogIn() {
        String operatorUuid = signUpForReview();
        when(accounts.updateStatus(operatorUuid, Status.PENDING_APPROVAL, Status.ACTIVE)).thenAnswer(call -> {
            ReflectionTestUtils.setField(storedAccount, "status", Status.ACTIVE);
            return 1;
        });
        var tokens = new TokenPair("test-access", "test-refresh", 900);
        when(sessions.start(operatorUuid, AccountType.OPERATOR)).thenReturn(tokens);

        receiveTempleResult(operatorUuid, "BusinessApproved");

        var result = login.login(new LoginCommand(EMAIL, PASSWORD));
        assertThat(result.accountUuid()).isEqualTo(operatorUuid);
        assertThat(result.status()).isEqualTo("ACTIVE");
        assertThat(result.tokens()).isEqualTo(tokens);
        assertThat(storedApplication.getStatus()).isEqualTo(OwnerApplication.Status.APPROVED);
    }

    @Test
    void rejectedOperatorCannotLogIn() {
        String operatorUuid = signUpForReview();
        when(accounts.findByUuidForUpdate(operatorUuid)).thenAnswer(call -> Optional.ofNullable(storedAccount));
        when(accounts.deleteByUuidAndStatus(operatorUuid, Status.PENDING_APPROVAL)).thenAnswer(call -> {
            storedAccount = null;
            return 1;
        });

        receiveTempleResult(operatorUuid, "BusinessRejected");

        assertLoginFails(ErrorCode.INVALID_CREDENTIALS);
        assertThat(storedApplication.getStatus()).isEqualTo(OwnerApplication.Status.REJECTED);
        verifyNoInteractions(sessions);
    }

    @Test
    void documentFailureRetainsProgressAndReleasesEmail() {
        var result = submit();
        when(accounts.deleteByUuidAndStatus(result.operatorUuid(), Status.PENDING_APPROVAL)).thenAnswer(call -> {
            storedAccount = null;
            return 1;
        });
        var failure = applicationEvent(result, "OperatorDocumentRegistrationFailed", "\"reasonCode\":\"INVALID_DOCUMENT\"");

        applicationListener.documentResult(failure);
        applicationListener.documentResult(failure);

        assertThat(storedApplication.getStatus()).isEqualTo(OwnerApplication.Status.DOCUMENT_FAILED);
        assertThat(storedApplication.getReasonCode()).isEqualTo("INVALID_DOCUMENT");
        assertLoginFails(ErrorCode.INVALID_CREDENTIALS);
        verify(accounts).deleteByUuidAndStatus(result.operatorUuid(), Status.PENDING_APPROVAL);
    }

    private String signUpForReview() {
        var result = submit();
        assertThat(result.status()).isEqualTo(OwnerApplication.Status.PENDING_DOCUMENT);
        assertLoginFails(ErrorCode.ACCOUNT_PENDING_APPROVAL);
        var fileUuids = List.of(UUID.randomUUID(), UUID.randomUUID());
        applicationListener.documentResult(applicationEvent(result, "OperatorDocumentRegistered",
                "\"fileUuids\":[\"%s\",\"%s\"]".formatted(fileUuids.get(0), fileUuids.get(1))));
        assertThat(storedApplication.getFileUuids()).containsExactlyElementsOf(fileUuids);
        assertThat(storedApplication.getStatus()).isEqualTo(OwnerApplication.Status.PENDING_REVIEW_SUBMISSION);
        applicationListener.reviewResult(applicationEvent(result, "OwnerReviewSubmitted",
                "\"approvalUuid\":\"%s\"".formatted(UUID.randomUUID())));
        assertThat(storedApplication.getStatus()).isEqualTo(OwnerApplication.Status.PENDING_REVIEW);
        verifyNoInteractions(sessions);
        verify(verificationStore).finish(eq(Purpose.OPERATOR_SIGNUP), eq(EMAIL), any(), eq(true));
        return result.operatorUuid();
    }

    private OwnerSignupService.Result submit() {
        var result = signup.signup(new OwnerSignupService.Command(EMAIL, PASSWORD, "김담당", TOKEN, "UNIQUE_NUMBER",
                "1234567890", "테스트 사찰", "대표자", LocalDate.of(2020, 1, 1),
                List.of(document(), document())));
        when(applications.findByApplicationUuid(result.applicationUuid().toString()))
                .thenReturn(Optional.of(storedApplication));
        when(applications.findByOperatorUuid(result.operatorUuid())).thenReturn(Optional.of(storedApplication));
        return result;
    }

    private static OwnerSignupDocument document() {
        String uuid = UUID.randomUUID().toString();
        return new OwnerSignupDocument(uuid, "documents/" + uuid + ".pdf", "document.pdf",
                "application/pdf", 123456L);
    }

    private ConsumerRecord<String, String> applicationEvent(OwnerSignupService.Result result, String type, String fields) {
        String body = """
                {"eventId":"%s","eventType":"%s","schemaVersion":1,
                 "payload":{"applicationUuid":"%s","operatorUuid":"%s",%s}}
                """.formatted(UUID.randomUUID(), type, result.applicationUuid(), result.operatorUuid(), fields);
        return new ConsumerRecord<>("owner-application-results", 0, 0L, result.applicationUuid().toString(), body);
    }

    private void receiveTempleResult(String operatorUuid, String eventType) {
        UUID eventId = UUID.randomUUID();
        when(events.markProcessed(eq(eventId.toString()), eq(eventType), any())).thenReturn(1);
        String body = """
                {"eventId":"%s","eventType":"%s","schemaVersion":1,"payload":{"operatorUuid":"%s"}}
                """.formatted(eventId, eventType, operatorUuid);
        listener.receive(new ConsumerRecord<>("owner-reviews", 0, 0L, operatorUuid, body));
    }

    private void assertLoginFails(ErrorCode code) {
        assertThatThrownBy(() -> login.login(new LoginCommand(EMAIL, PASSWORD)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(code));
    }
}
