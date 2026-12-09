package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.account.AccountDetails;
import com.nirvana.auth.dto.account.UpdateMyAccountCommand;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;

import tools.jackson.databind.json.JsonMapper;

class UserAccountUpdateTest {
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final UserAccountService service = new UserAccountService(accounts, mock(MarketingConsentService.class),
            mock(OutboxEventRepository.class), mock(ProcessedEventRepository.class), JsonMapper.builder().build(),
            new BCryptPasswordEncoder(4), mock(com.nirvana.auth.repository.SocialAccountRepository.class));

    @Test
    void replacesPhoneAndGender() {
        UserAccount account = account(UserAccount.Gender.FEMALE, UserAccount.Status.ACTIVE);
        when(accounts.findByUuidForUpdate(account.getUuid())).thenReturn(Optional.of(account));

        AccountDetails details = service.updateMyAccount(account.getUuid(),
                new UpdateMyAccountCommand("01098765432", UserAccount.Gender.MALE));

        assertThat(account.getPhone()).isEqualTo("01098765432");
        assertThat(account.getGender()).isEqualTo(UserAccount.Gender.MALE);
        assertThat(details.phone()).isEqualTo("01098765432");
        assertThat(details.gender()).isEqualTo(UserAccount.Gender.MALE);
        assertThat(details.email()).isEqualTo("member@example.com");
    }

    @Test
    void clearsGenderWhenNull() {
        UserAccount account = account(UserAccount.Gender.FEMALE, UserAccount.Status.ACTIVE);
        when(accounts.findByUuidForUpdate(account.getUuid())).thenReturn(Optional.of(account));

        service.updateMyAccount(account.getUuid(), new UpdateMyAccountCommand("01012345678", null));

        assertThat(account.getGender()).isNull();
    }

    @Test
    void allowsPendingRegistrationAccount() {
        UserAccount account = account(null, UserAccount.Status.PENDING_REGISTRATION);
        when(accounts.findByUuidForUpdate(account.getUuid())).thenReturn(Optional.of(account));

        service.updateMyAccount(account.getUuid(), new UpdateMyAccountCommand("01098765432", UserAccount.Gender.MALE));

        assertThat(account.getPhone()).isEqualTo("01098765432");
    }

    @Test
    void rejectsWithdrawnAccount() {
        UserAccount account = account(UserAccount.Gender.FEMALE, UserAccount.Status.WITHDRAWN);
        when(accounts.findByUuidForUpdate(account.getUuid())).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.updateMyAccount(account.getUuid(),
                new UpdateMyAccountCommand("01098765432", null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
        assertThat(account.getPhone()).isEqualTo("01012345678");
    }

    @Test
    void rejectsMissingAccount() {
        when(accounts.findByUuidForUpdate("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateMyAccount("missing", new UpdateMyAccountCommand("01098765432", null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }

    private static UserAccount account(UserAccount.Gender gender, UserAccount.Status status) {
        UserAccount account = UserAccount.generalBuilder()
                .email("member@example.com")
                .passwordHash("hash")
                .phone("01012345678")
                .gender(gender)
                .requiredTermsAgreedAt(LocalDateTime.of(2026, 11, 30, 1, 2, 3))
                .build();
        ReflectionTestUtils.setField(account, "status", status);
        return account;
    }
}
