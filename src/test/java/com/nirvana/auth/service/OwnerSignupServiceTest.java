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
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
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
    private final OwnerReviewGateway reviews = mock(OwnerReviewGateway.class);
    private final OperatorSignupEmailVerificationService verification = mock(OperatorSignupEmailVerificationService.class);
    private final OwnerSignupService service = new OwnerSignupService(accounts, passwords, reviews, verification);
    private final OwnerSignupService.Command command = new OwnerSignupService.Command(
            EMAIL, PASSWORD, "김담당", TOKEN, "UNIQUE_NUMBER", "1234567890", "사찰", "대표자",
            LocalDate.of(2020, 1, 1), UUID.randomUUID());

    @BeforeEach
    @SuppressWarnings("unchecked")
    void runActionWhenTokenIsValid() {
        when(verification.withVerifiedEmail(eq(EMAIL), eq(TOKEN), any()))
                .thenAnswer(call -> ((Supplier<Object>) call.getArgument(2)).get());
    }

    @Test
    void storesPendingAccountWithNameAndTermsAndReturnsTempleReviewId() {
        UUID reviewUuid = UUID.randomUUID();
        when(reviews.isConfigured()).thenReturn(true);
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwords.encode(PASSWORD)).thenReturn("test-hash");
        when(accounts.saveAndFlush(any(OperatorAccount.class))).thenAnswer(call -> call.getArgument(0));
        when(reviews.submit(any())).thenReturn(reviewUuid);

        var result = service.signup(command);

        assertThat(result.status()).isEqualTo(OperatorAccount.Status.PENDING_APPROVAL);
        assertThat(result.approvalRequestUuid()).isEqualTo(reviewUuid);
        verify(accounts).saveAndFlush(org.mockito.ArgumentMatchers.<OperatorAccount>argThat(account ->
                "김담당".equals(account.getName()) && account.getRequiredTermsAgreedAt() != null));
        verify(reviews).submit(new OwnerReviewGateway.Submission(result.operatorUuid(), command.registrationType(),
                command.registrationNumber(), command.businessName(), command.representativeName(),
                command.openingDate(), command.certificateMediaUuid()));
    }

    @Test
    void rejectsInvalidTokenBeforeTouchingAccounts() {
        when(reviews.isConfigured()).thenReturn(true);
        when(verification.withVerifiedEmail(eq(EMAIL), eq(TOKEN), any()))
                .thenThrow(new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));

        assertThatThrownBy(() -> service.signup(command))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));
        verifyNoInteractions(accounts, passwords);
        verify(reviews, never()).submit(any());
    }

    @Test
    void retriesWithSameOperatorAfterReviewUnavailable() {
        var pending = pendingAccount();
        when(reviews.isConfigured()).thenReturn(true);
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(pending));
        when(passwords.matches(PASSWORD, "test-hash")).thenReturn(true);
        when(reviews.submit(any())).thenThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE))
                .thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.signup(command)).isInstanceOf(BusinessException.class);
        assertThat(service.signup(command).operatorUuid()).isEqualTo(pending.getUuid());
        verify(accounts, never()).saveAndFlush(any());
    }

    @Test
    void leavesDatabaseUntouchedWhenReviewIntegrationIsUnconfigured() {
        assertThatThrownBy(() -> service.signup(command)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(accounts, passwords, verification);
    }

    @Test
    void rejectsRetryWhenPasswordDoesNotMatch() {
        when(reviews.isConfigured()).thenReturn(true);
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(pendingAccount()));

        assertThatThrownBy(() -> service.signup(command)).isInstanceOf(BusinessException.class);
        verify(reviews, never()).submit(any());
    }

    @Test
    void sendsCodeWhenNoOperatorUsesEmail() {
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());

        service.sendEmailCode("Owner@example.invalid");

        verify(accounts).findByEmail(EMAIL);
        verify(verification).sendCode("Owner@example.invalid");
    }

    @Test
    void sendsCodeForPendingOperatorSoTheyCanReapply() {
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(pendingAccount()));

        service.sendEmailCode(EMAIL);

        verify(verification).sendCode(EMAIL);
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
