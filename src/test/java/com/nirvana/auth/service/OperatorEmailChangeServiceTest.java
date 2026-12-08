package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import com.nirvana.auth.repository.OperatorAccountRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class OperatorEmailChangeServiceTest {
    private static final String NEW_EMAIL = "new@temple.invalid";
    private static final String SID = "current-session";
    private final String operatorUuid = UUID.randomUUID().toString();
    private final OperatorAccount account = OperatorAccount.staff(operatorUuid, "old@temple.invalid", "hash", "김직원");
    private final String key = operatorUuid + ":" + NEW_EMAIL;
    private final UUID token = UUID.randomUUID();
    private final EmailVerificationRedisRepository redis = mock(EmailVerificationRedisRepository.class);
    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final OperatorEmailChangeService service = new OperatorEmailChangeService(
            new OperatorEmailChangeVerification(mock(JavaMailSender.class), "sender@example.invalid", redis),
            accounts, sessions, transactions);

    @Test
    void rejectsMissingAccountAndUsedEmailBeforeSending() {
        assertThatThrownBy(() -> service.sendCode(operatorUuid, NEW_EMAIL))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));

        when(accounts.existsByUuid(operatorUuid)).thenReturn(true);
        when(accounts.findByEmail(NEW_EMAIL)).thenReturn(Optional.of(account));
        assertThatThrownBy(() -> service.sendCode(operatorUuid, "NEW@temple.invalid"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_USED));
        verify(redis, never()).reserveSend(any(), anyString(), any());
    }

    @Test
    void verifiesCodeInOperatorScope() {
        when(accounts.existsByUuid(operatorUuid)).thenReturn(true);
        when(redis.verifyCode(eq(Purpose.OPERATOR_EMAIL_CHANGE), eq(key), eq("123456"), any())).thenReturn(true);

        UUID result = service.verifyCode(operatorUuid, "NEW@temple.invalid", "123456");

        verify(redis).verifyCode(Purpose.OPERATOR_EMAIL_CHANGE, key, "123456", result);
    }

    @Test
    void changesEmailAndRevokesOtherSessionsWithValidProof() {
        allowChangeTransaction();

        assertThat(service.change(operatorUuid, SID, NEW_EMAIL, token)).isEqualTo(NEW_EMAIL);

        assertThat(account.getEmail()).isEqualTo(NEW_EMAIL);
        verify(accounts).flush();
        verify(sessions).revokeOtherSessions(operatorUuid, SID);
        verify(redis).finish(eq(Purpose.OPERATOR_EMAIL_CHANGE), eq(key), any(), eq(true));
    }

    @Test
    void rejectsProofOfAnotherAccountOrAddress() {
        assertThatThrownBy(() -> service.change(operatorUuid, SID, "other@temple.invalid", token))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));
        verifyNoInteractions(accounts, sessions, transactions);
    }

    @Test
    void rechecksDuplicateAndKeepsEmailWhenChangeFails() {
        allowChangeTransaction();
        when(accounts.findByEmail(NEW_EMAIL)).thenReturn(Optional.of(OperatorAccount.staff(
                UUID.randomUUID().toString(), NEW_EMAIL, "hash", "김직원")));

        assertThatThrownBy(() -> service.change(operatorUuid, SID, NEW_EMAIL, token))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_USED));

        assertThat(account.getEmail()).isEqualTo("old@temple.invalid");
        verifyNoInteractions(sessions);
        verify(redis).finish(eq(Purpose.OPERATOR_EMAIL_CHANGE), eq(key), any(), eq(false));
    }

    @Test
    void keepsEmailWhenSessionsCannotBeRevoked() {
        allowChangeTransaction();
        when(sessions.revokeOtherSessions(operatorUuid, SID))
                .thenThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> service.change(operatorUuid, SID, NEW_EMAIL, token))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
        verify(transactions).rollback(any());
    }

    private void allowChangeTransaction() {
        when(redis.reserveToken(eq(Purpose.OPERATOR_EMAIL_CHANGE), eq(key), eq(token), any())).thenReturn(true);
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(accounts.findByUuidForUpdate(operatorUuid)).thenReturn(Optional.of(account));
    }
}
