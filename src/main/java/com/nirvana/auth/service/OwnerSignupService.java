package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OwnerSignupService {
    private final OperatorAccountRepository accounts;
    private final PasswordEncoder passwords;
    private final OwnerReviewGateway reviews;

    public Result signup(Command command) {
        if (!reviews.isConfigured()) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
        String email = command.email().toLowerCase(Locale.ROOT);
        OperatorAccount account = accounts.findByEmail(email)
                .map(existing -> requireRetryable(existing, command.password()))
                .orElseGet(() -> createPending(email, command.password()));
        UUID requestUuid = reviews.submit(new OwnerReviewGateway.Submission(account.getUuid(),
                command.registrationType(), command.registrationNumber(), command.businessName(),
                command.representativeName(), command.openingDate(), command.certificateMediaUuid()));
        return new Result(account.getUuid(), requestUuid, account.getStatus());
    }

    private OperatorAccount createPending(String email, String password) {
        try {
            return accounts.saveAndFlush(OperatorAccount.pendingApproval(email, passwords.encode(password)));
        } catch (DataIntegrityViolationException exception) {
            return accounts.findByEmail(email).map(account -> requireRetryable(account, password))
                    .orElseThrow(() -> exception);
        }
    }

    private OperatorAccount requireRetryable(OperatorAccount account, String password) {
        if (account.getStatus() != OperatorAccount.Status.PENDING_APPROVAL
                || !passwords.matches(password, account.passwordHash().orElseThrow())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
        }
        return account;
    }

    public record Command(String email, String password, String registrationType, String registrationNumber,
                          String businessName, String representativeName, LocalDate openingDate, UUID certificateMediaUuid) {
        @Override
        public String toString() {
            return "OwnerSignupCommand";
        }
    }

    public record Result(String operatorUuid, UUID approvalRequestUuid, OperatorAccount.Status status) {
    }
}
