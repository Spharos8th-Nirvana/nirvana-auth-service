package com.nirvana.auth.service;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginResult;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import java.util.EnumSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 사찰 운영자 로그인 (AUTH-22·24~34).
 * 비밀번호 확인과 실패 횟수는 {@link PasswordAuthenticator}가 맡고, 여기서는 비밀번호가 맞은 뒤 계정 상태를 알린다.
 * 역할·소속 사찰은 토큰에 넣지 않는다(AUTH-34).
 */
@Service
@RequiredArgsConstructor
public class OperatorLoginService {

    private static final AccountType TYPE = AccountType.OPERATOR;
    private static final Set<OperatorAccount.Status> BLOCKED =
            EnumSet.of(OperatorAccount.Status.INACTIVE, OperatorAccount.Status.SUSPENDED);

    private final OperatorAccountRepository accounts;
    private final PasswordAuthenticator authenticator;
    private final SessionService sessions;

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 10)
    public LoginResult login(LoginCommand command) {
        OperatorAccount account = authenticator.authenticate(TYPE, command.email(), command.password(),
                accounts::findByEmailForSession, OperatorAccount::getEmail, OperatorAccount::passwordHash);
        if (BLOCKED.contains(account.getStatus())) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        if (account.getStatus() == OperatorAccount.Status.PENDING_APPROVAL) {
            throw new BusinessException(ErrorCode.ACCOUNT_PENDING_APPROVAL);
        }

        TokenPair tokens = sessions.start(account.getUuid(), TYPE);
        return new LoginResult(tokens, account.getUuid(), TYPE, account.getStatus().name());
    }
}
