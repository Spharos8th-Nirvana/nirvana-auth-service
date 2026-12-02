package com.nirvana.auth.service;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 이메일·비밀번호 로그인의 공통 흐름 (AUTH-24·26~29). 일반 회원·운영자·관리자 로그인이 함께 쓴다.
 * 잠금을 먼저 확인하고, 계정이 없거나 비밀번호가 없어도 같은 비용의 bcrypt 비교를 거친 뒤 같은 실패로 센다.
 * 계정 상태는 비밀번호가 맞은 뒤 호출한 쪽이 확인한다.
 */
@Component
public class PasswordAuthenticator {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final LoginAttemptRedisRepository attempts;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public PasswordAuthenticator(LoginAttemptRedisRepository attempts, PasswordEncoder passwordEncoder) {
        this.attempts = attempts;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * 비밀번호가 맞는 계정을 돌려주고 실패 횟수를 지운다.
     *
     * @param finder       앞뒤 공백을 지운 이메일로 로그인 대상 계정을 찾는다. 로그인할 수 없는 계정(탈퇴 등)은 빈 값
     * @param passwordHash 계정의 비밀번호 해시. 비밀번호가 없는 계정(소셜 전용)은 빈 값
     * @throws BusinessException 잠겨 있으면 LOGIN_LOCKED, 계정이 없거나 비밀번호가 틀리면 INVALID_CREDENTIALS
     */
    public <T> T authenticate(AccountType type, String email, String password,
                              Function<String, Optional<T>> finder, Function<T, Optional<String>> passwordHash) {
        String normalizedEmail = email.strip();
        if (attempts.isLocked(type, normalizedEmail)) {
            throw new BusinessException(ErrorCode.LOGIN_LOCKED);
        }

        Optional<T> found = finder.apply(normalizedEmail);
        if (!passwordMatches(password, found.flatMap(passwordHash))) {
            attempts.recordFailure(type, normalizedEmail);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        attempts.clearFailures(type, normalizedEmail);
        return found.orElseThrow();
    }

    /** 계정이 없거나 소셜 전용이어도 더미 해시와 한 번 비교해 응답 시간을 맞춘다. */
    private boolean passwordMatches(String password, Optional<String> storedHash) {
        boolean tooLong = password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
        String candidate = tooLong ? "" : password;
        boolean matched = passwordEncoder.matches(candidate, storedHash.orElse(dummyHash));
        return matched && !tooLong && storedHash.isPresent();
    }
}
