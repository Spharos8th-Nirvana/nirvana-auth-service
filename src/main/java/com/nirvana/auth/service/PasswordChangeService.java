package com.nirvana.auth.service;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로그인한 일반 회원의 비밀번호 변경 (AUTH-74). */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordChangeService {
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;

    /**
     * 현재 비밀번호를 확인한 뒤 새 비밀번호로 바꾸고, 요청한 브라우저(currentSid)를 뺀 나머지 세션을 끊는다.
     * 세션을 먼저 끊고 비밀번호를 저장한다. 세션을 끊지 못하면(Redis 장애 등) 비밀번호도 바꾸지 않는다.
     *
     * @throws BusinessException 계정 없음·탈퇴 완료 또는 currentSid가 이 계정의 살아 있는 세션이 아니면 UNAUTHORIZED,
     *                           소셜 전용 계정이면 FORBIDDEN, 현재 비밀번호가 틀리면 PASSWORD_MISMATCH
     */
    @Transactional(timeout = 10)
    public void change(String userUuid, String currentSid, String currentPassword, String newPassword) {
        UserAccount account = accounts.findByUuidForUpdate(userUuid)
                .filter(found -> found.getStatus() != UserAccount.Status.WITHDRAWN)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        String storedHash = account.passwordHash()
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
        if (!passwordEncoder.matches(currentPassword, storedHash)) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }

        String newHash = passwordEncoder.encode(newPassword);
        long revoked = sessions.revokeOtherSessions(userUuid, currentSid);
        account.changePasswordHash(newHash);
        log.info("Password changed. userUuid={} revokedSessions={}", userUuid, revoked);
    }
}
