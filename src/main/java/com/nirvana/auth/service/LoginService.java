package com.nirvana.auth.service;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginResult;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 일반 회원 로그인 (AUTH-21·24~31).
 * 계정 존재 여부를 드러내지 않도록 비밀번호가 맞은 뒤에만 계정 상태를 알리고,
 * 없는 계정도 같은 비용의 bcrypt 비교를 거친 뒤 같은 실패로 센다.
 */
@Service
public class LoginService {

    private static final AccountType TYPE = AccountType.USER;
    private static final int BCRYPT_MAX_BYTES = 72;
    private static final Set<UserAccount.Status> BLOCKED =
            EnumSet.of(UserAccount.Status.INACTIVE, UserAccount.Status.SUSPENDED);

    private final UserAccountRepository accounts;
    private final LoginAttemptRedisRepository attempts;
    private final SessionService sessions;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public LoginService(UserAccountRepository accounts, LoginAttemptRedisRepository attempts,
                        SessionService sessions, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.attempts = attempts;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public LoginResult login(LoginCommand command) {
        String email = command.email().strip();
        if (attempts.isLocked(TYPE, email)) {
            throw new BusinessException(ErrorCode.LOGIN_LOCKED);
        }

        Optional<UserAccount> found = accounts.findByEmailActive(email)
                .filter(account -> account.getStatus() != UserAccount.Status.WITHDRAWN);
        Optional<String> storedHash = found.flatMap(UserAccount::passwordHash);
        if (!passwordMatches(command.password(), storedHash)) {
            attempts.recordFailure(TYPE, email);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        attempts.clearFailures(TYPE, email);
        UserAccount account = found.orElseThrow();
        if (BLOCKED.contains(account.getStatus())) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }

        TokenPair tokens = sessions.start(account.getUuid(), TYPE);
        return new LoginResult(tokens, account.getUuid(), TYPE, account.getStatus().name());
    }

    /** 계정이 없거나 소셜 전용이어도 더미 해시와 한 번 비교해 응답 시간을 맞춘다. */
    private boolean passwordMatches(String password, Optional<String> storedHash) {
        boolean tooLong = password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
        String candidate = tooLong ? "" : password;
        boolean matched = passwordEncoder.matches(candidate, storedHash.orElse(dummyHash));
        return matched && !tooLong && storedHash.isPresent();
    }
}
