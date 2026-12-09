package com.nirvana.auth.service;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.repository.SocialAccountRepository;
import java.util.Optional;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginResult;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.EnumSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 일반 회원 로그인 (AUTH-21·24~31).
 * 비밀번호 확인과 실패 횟수는 {@link PasswordAuthenticator}가 맡고, 여기서는 비밀번호가 맞은 뒤 계정 상태를 알린다.
 */
@Service
@RequiredArgsConstructor
public class LoginService {

    private static final AccountType TYPE = AccountType.USER;
    private static final Set<UserAccount.Status> BLOCKED =
            EnumSet.of(UserAccount.Status.INACTIVE, UserAccount.Status.SUSPENDED);

    private final UserAccountRepository accounts;
    private final PasswordAuthenticator authenticator;
    private final SessionService sessions;
    private final SocialAccountRepository socialAccounts;

    // Keep the account locked through session creation, so a password change cannot miss this session.
    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 10)
    public LoginResult login(LoginCommand command) {
        UserAccount account = authenticator.authenticate(TYPE, command.email(), command.password(),
                email -> accounts.findByEmailActiveForSession(email)
                        .filter(found -> found.getStatus() != UserAccount.Status.WITHDRAWN),
                UserAccount::getEmail, UserAccount::passwordHash);
        return startSession(account);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 10)
    public Optional<LoginResult> loginWithSocialIdentity(SocialProvider provider, String subject) {
        return socialAccounts.findAccountUuid(provider, subject)
                .flatMap(accounts::findByUuidForUpdate)
                .filter(account -> account.getStatus() != UserAccount.Status.WITHDRAWN)
                .map(this::startSession);
    }

    private LoginResult startSession(UserAccount account) {
        if (BLOCKED.contains(account.getStatus())) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }

        TokenPair tokens = sessions.start(account.getUuid(), TYPE);
        return new LoginResult(tokens, account.getUuid(), TYPE, account.getStatus().name());
    }
}
