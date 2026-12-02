package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class PasswordAuthenticatorTest {
    @Test
    void sharesFailureAndLockForInputsResolvedToTheSameAccount() {
        String storedEmail = "member@example.invalid";
        String alternateEmail = "mémber@example.invalid";
        String password = "ExampleSignup1234!";
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        LoginAttemptRedisRepository attempts = mock(LoginAttemptRedisRepository.class);
        PasswordAuthenticator authenticator = new PasswordAuthenticator(attempts, encoder);
        String hash = encoder.encode(password);
        Function<String, Optional<String>> finder = email ->
                alternateEmail.equals(email) ? Optional.of(storedEmail) : Optional.empty();

        assertThatThrownBy(() -> authenticator.authenticate(AccountType.USER, alternateEmail,
                "WrongPassword1!", finder, Function.identity(), email -> Optional.of(hash)))
                .isInstanceOfSatisfying(BusinessException.class,
                        failure -> assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));
        verify(attempts).recordFailure(AccountType.USER, storedEmail);

        when(attempts.isLocked(AccountType.USER, storedEmail)).thenReturn(true);
        assertThatThrownBy(() -> authenticator.authenticate(AccountType.USER, alternateEmail,
                password, finder, Function.identity(), email -> Optional.of(hash)))
                .isInstanceOfSatisfying(BusinessException.class,
                        failure -> assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.LOGIN_LOCKED));
    }
}
