package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class EmailChangeServiceTest {
    private static final String NEW_EMAIL = "new@example.invalid";
    private static final String SID = "current-session";
    private final UserAccount account = UserAccount.general("old@example.invalid", "hash",
            "01012345678", null, LocalDateTime.of(2026, 12, 3, 0, 0));
    private final String userUuid = account.getUuid();
    private final String key = userUuid + ":" + NEW_EMAIL;
    private final UUID token = UUID.randomUUID();
    private final EmailVerificationRedisRepository redis = mock(EmailVerificationRedisRepository.class);
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final EmailChangeService service = new EmailChangeService(
            new EmailChangeVerification(mock(JavaMailSender.class), "sender@example.invalid", redis),
            accounts, sessions, transactions);

    @Test
    void verifiesCodeInAccountAndEmailScope() {
        when(accounts.findByUuid(userUuid)).thenReturn(Optional.of(account));
        when(redis.verifyCode(eq(Purpose.EMAIL_CHANGE), eq(key), eq("123456"), any())).thenReturn(true);

        UUID result = service.verifyCode(userUuid, "NEW@example.invalid", "123456");

        verify(redis).verifyCode(Purpose.EMAIL_CHANGE, key, "123456", result);
    }

    @Test
    void changesEmailAndRevokesOtherSessionsWithValidProof() {
        allowChangeTransaction();

        assertThat(service.change(userUuid, SID, NEW_EMAIL, token)).isEqualTo(NEW_EMAIL);

        assertThat(account.getEmail()).isEqualTo(NEW_EMAIL);
        verify(accounts).flush();
        verify(sessions).revokeOtherSessions(userUuid, SID);
        verify(redis).finish(eq(Purpose.EMAIL_CHANGE), eq(key), any(), eq(true));
    }

    @Test
    void rejectsProofFromDifferentAccountOrAddressBeforeStartingTransaction() {
        String anotherUser = UUID.randomUUID().toString();
        assertThatThrownBy(() -> service.change(anotherUser, SID, NEW_EMAIL, token))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));
        assertThatThrownBy(() -> service.change(userUuid, SID, "other@example.invalid", token))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));
        verify(redis).reserveToken(eq(Purpose.EMAIL_CHANGE), eq(anotherUser + ":" + NEW_EMAIL), eq(token), any());
        verify(redis).reserveToken(eq(Purpose.EMAIL_CHANGE), eq(userUuid + ":other@example.invalid"), eq(token), any());
        verifyNoInteractions(accounts, sessions, transactions);
    }

    @Test
    void rechecksDuplicateEmailAndLeavesProofAvailableWhenChangeFails() {
        allowChangeTransaction();
        when(accounts.existsByEmailActive(NEW_EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> service.change(userUuid, SID, NEW_EMAIL, token))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_USED));

        assertThat(account.getEmail()).isEqualTo("old@example.invalid");
        verifyNoInteractions(sessions);
        verify(redis).finish(eq(Purpose.EMAIL_CHANGE), eq(key), any(), eq(false));
    }

    private void allowChangeTransaction() {
        when(redis.reserveToken(eq(Purpose.EMAIL_CHANGE), eq(key), eq(token), any())).thenReturn(true);
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(accounts.findByUuidForUpdate(userUuid)).thenReturn(Optional.of(account));
    }
}
