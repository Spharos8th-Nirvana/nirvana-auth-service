package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.signup.OwnerSignupDocument;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.domain.OwnerApplication;
import com.nirvana.auth.repository.OwnerApplicationRepository;
import java.util.List;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class OwnerSignupServiceTest {
    private static final String EMAIL = "owner@example.invalid";
    private static final String PASSWORD = "Example123";
    private static final UUID TOKEN = UUID.fromString("5d6acd75-b9bd-4dbc-850a-247fc5c0b549");
    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final OwnerSignupEvents events = mock(OwnerSignupEvents.class);
    private final OwnerApplicationRepository applications = mock(OwnerApplicationRepository.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final OperatorSignupEmailVerificationService verification = mock(OperatorSignupEmailVerificationService.class);
    private final OwnerSignupService service = new OwnerSignupService(accounts, applications, passwords, events, verification, transactionManager);
    private final OwnerSignupService.Command command = new OwnerSignupService.Command(
            EMAIL, PASSWORD, "김담당", TOKEN, "UNIQUE_NUMBER", "1234567890", "사찰", "대표자",
            LocalDate.of(2020, 1, 1), List.of(document()));

    private static OwnerSignupDocument document() {
        String uuid = UUID.randomUUID().toString();
        return new OwnerSignupDocument(uuid, "documents/" + uuid + ".pdf", "document.pdf",
                "application/pdf", 123456L);
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void runActionWhenTokenIsValid() {
        when(verification.withVerifiedEmail(eq(EMAIL), eq(TOKEN), any()))
                .thenAnswer(call -> ((Supplier<Object>) call.getArgument(2)).get());
    }

    @Test
    void storesPendingAccountAndQueuesDocumentRegistration() {

        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwords.encode(PASSWORD)).thenReturn("test-hash");
        when(accounts.saveAndFlush(any(OperatorAccount.class))).thenAnswer(call -> call.getArgument(0));
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(applications.save(any(OwnerApplication.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.signup(command);

        assertThat(result.status()).isEqualTo(OwnerApplication.Status.PENDING_DOCUMENT);
        assertThat(result.statusToken()).isNotEqualTo(result.applicationUuid());
        verify(accounts).saveAndFlush(org.mockito.ArgumentMatchers.<OperatorAccount>argThat(account ->
                "김담당".equals(account.getName()) && account.getRequiredTermsAgreedAt() != null));
        verify(events).enqueue(result.applicationUuid().toString(), "OperatorDocumentRegistrationRequested",
                new OwnerSignupEvents.DocumentRequest(result.applicationUuid().toString(), result.operatorUuid(),
                        command.documents()));
    }

    @Test
    void rejectsInvalidTokenBeforeTouchingAccounts() {
        when(verification.withVerifiedEmail(eq(EMAIL), eq(TOKEN), any()))
                .thenThrow(new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));

        assertThatThrownBy(() -> service.signup(command))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));
        verifyNoInteractions(accounts, passwords);
        verifyNoInteractions(events, applications);
    }

    @Test
    void rejectsAnExistingPendingApplication() {
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(pendingAccount()));

        assertThatThrownBy(() -> service.signup(command))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_USED));
        verifyNoInteractions(events, applications);
    }

    @Test
    void sendsCodeWhenNoOperatorUsesEmail() {
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());

        service.sendEmailCode("Owner@example.invalid");

        verify(accounts).findByEmail(EMAIL);
        verify(verification).sendCode("Owner@example.invalid");
    }

    @Test
    void rejectsEmailOfActiveOperatorWithoutSendingCode() {
        var active = pendingAccount();
        ReflectionTestUtils.setField(active, "status", OperatorAccount.Status.ACTIVE);
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(active));

        assertThatThrownBy(() -> service.sendEmailCode(EMAIL))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_USED));
        verify(verification, never()).sendCode(any());
    }

    private static OperatorAccount pendingAccount() {
        return OperatorAccount.pendingApproval(EMAIL, "test-hash", "김담당", LocalDateTime.of(2026, 12, 8, 0, 0));
    }
}
