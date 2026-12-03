package com.nirvana.auth.service;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class EmailChangeService {
    private final EmailChangeVerification verification;
    private final UserAccountRepository accounts;
    private final SessionService sessions;
    private final TransactionTemplate transaction;

    public EmailChangeService(EmailChangeVerification verification, UserAccountRepository accounts,
                              SessionService sessions, PlatformTransactionManager transactionManager) {
        this.verification = verification;
        this.accounts = accounts;
        this.sessions = sessions;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setTimeout(10);
    }

    public void sendCode(String userUuid, String email) {
        requireAccount(accounts.findByUuid(userUuid));
        String address = normalize(email);
        requireAvailable(address);
        verification.sendChangeCode(userUuid, address);
    }

    public UUID verifyCode(String userUuid, String email, String code) {
        requireAccount(accounts.findByUuid(userUuid));
        return verification.verifyChangeCode(userUuid, normalize(email), code);
    }

    public String change(String userUuid, String currentSid, String email, UUID token) {
        String address = normalize(email);
        try {
            return verification.withVerifiedChange(userUuid, address, token, () -> transaction.execute(status -> {
                UserAccount account = requireAccount(accounts.findByUuidForUpdate(userUuid));
                requireAvailable(address);
                account.changeEmail(address);
                accounts.flush();
                sessions.revokeOtherSessions(userUuid, currentSid);
                return account.getEmail();
            }));
        } catch (DataIntegrityViolationException exception) {
            requireAvailable(address);
            throw exception;
        }
    }

    private void requireAvailable(String email) {
        if (accounts.existsByEmailActive(email)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
        }
    }

    private static UserAccount requireAccount(Optional<UserAccount> account) {
        return account.filter(found -> found.getStatus() != UserAccount.Status.WITHDRAWN)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    private static String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
