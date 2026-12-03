package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class OwnerSignupServiceTest {
    private static final String EMAIL = "owner@example.invalid";
    private static final String PASSWORD = "Example123";
    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final OwnerReviewGateway reviews = mock(OwnerReviewGateway.class);
    private final OwnerSignupService service = new OwnerSignupService(accounts, passwords, reviews);
    private final OwnerSignupService.Command command = new OwnerSignupService.Command(
            EMAIL, PASSWORD, "UNIQUE_NUMBER", "1234567890", "사찰", "대표자", LocalDate.of(2020, 1, 1), UUID.randomUUID());

    @Test
    void storesPendingAccountAndReturnsTempleReviewId() {
        UUID reviewUuid = UUID.randomUUID();
        when(reviews.isConfigured()).thenReturn(true);
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwords.encode(PASSWORD)).thenReturn("test-hash");
        when(accounts.saveAndFlush(any(OperatorAccount.class))).thenAnswer(call -> call.getArgument(0));
        when(reviews.submit(any())).thenReturn(reviewUuid);

        var result = service.signup(command);

        assertThat(result.status()).isEqualTo(OperatorAccount.Status.PENDING_APPROVAL);
        assertThat(result.approvalRequestUuid()).isEqualTo(reviewUuid);
        verify(reviews).submit(new OwnerReviewGateway.Submission(result.operatorUuid(), command.registrationType(),
                command.registrationNumber(), command.businessName(), command.representativeName(),
                command.openingDate(), command.certificateMediaUuid()));
    }

    @Test
    void retriesWithSameOperatorAfterReviewUnavailable() {
        var pending = OperatorAccount.pendingApproval(EMAIL, "test-hash");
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
        verifyNoInteractions(accounts, passwords);
    }

    @Test
    void rejectsRetryWhenPasswordDoesNotMatch() {
        when(reviews.isConfigured()).thenReturn(true);
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(OperatorAccount.pendingApproval(EMAIL, "test-hash")));

        assertThatThrownBy(() -> service.signup(command)).isInstanceOf(BusinessException.class);
        verify(reviews, never()).submit(any());
    }
}
