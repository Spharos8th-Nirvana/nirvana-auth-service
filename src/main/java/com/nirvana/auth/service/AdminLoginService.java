package com.nirvana.auth.service;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.domain.Admin;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginResult;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.AdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 플랫폼 관리자 로그인 (AUTH-23~33).
 * 비밀번호 확인과 실패 횟수는 {@link PasswordAuthenticator}가 맡고, 여기서는 비밀번호가 맞은 뒤 계정 상태를 알린다.
 * 삭제된 관리자는 없는 계정으로 보고, role(ADMIN·SUPER_ADMIN)은 토큰에 넣지 않는다(AUTH-33).
 */
@Service
@RequiredArgsConstructor
public class AdminLoginService {

    private static final AccountType TYPE = AccountType.ADMIN;

    private final AdminRepository admins;
    private final PasswordAuthenticator authenticator;
    private final SessionService sessions;

    @Transactional(readOnly = true)
    public LoginResult login(LoginCommand command) {
        Admin admin = authenticator.authenticate(TYPE, command.email(), command.password(),
                admins::findByEmailAndDeletedAtIsNull, Admin::getEmail, Admin::passwordHash);
        if (admin.getStatus() != Admin.Status.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }

        TokenPair tokens = sessions.start(admin.getUuid(), TYPE);
        return new LoginResult(tokens, admin.getUuid(), TYPE, admin.getStatus().name());
    }
}
