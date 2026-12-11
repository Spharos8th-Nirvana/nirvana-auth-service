package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.domain.OwnerApplication;
import com.nirvana.auth.domain.OwnerApplication.Status;
import com.nirvana.auth.dto.signup.OwnerSignupDocument;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.OwnerApplicationRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OwnerSignupService {
    private final OperatorAccountRepository accounts;
    private final OwnerApplicationRepository applications;
    private final PasswordEncoder passwords;
    private final OwnerSignupEvents events;
    private final OperatorSignupEmailVerificationService emailVerification;
    private final TransactionTemplate transaction;

    public OwnerSignupService(OperatorAccountRepository accounts, OwnerApplicationRepository applications,
                              PasswordEncoder passwords, OwnerSignupEvents events,
                              OperatorSignupEmailVerificationService emailVerification,
                              PlatformTransactionManager transactionManager) {
        this.accounts = accounts;
        this.applications = applications;
        this.passwords = passwords;
        this.events = events;
        this.emailVerification = emailVerification;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public void sendEmailCode(String email) {
        requireAvailableEmail(email.toLowerCase(Locale.ROOT));
        emailVerification.sendCode(email);
    }

    public Result signup(Command command) {
        String email = command.email().toLowerCase(Locale.ROOT);
        return emailVerification.withVerifiedEmail(email, command.verificationToken(), () -> {
            try {
                return transaction.execute(status -> submit(email, command));
            } catch (DataIntegrityViolationException exception) {
                requireAvailableEmail(email);
                throw exception;
            }
        });
    }

    private Result submit(String email, Command command) {
        requireAvailableEmail(email);
        var account = accounts.saveAndFlush(OperatorAccount.pendingApproval(email, passwords.encode(command.password()),
                command.name(), LocalDateTime.now(ZoneOffset.UTC)));
        var application = applications.save(new OwnerApplication(account.getUuid(), command.registrationType(),
                command.registrationNumber(), command.businessName(), command.representativeName(), command.openingDate()));
        String applicationUuid = application.getApplicationUuid();
        events.enqueue(applicationUuid, "OperatorDocumentRegistrationRequested", new OwnerSignupEvents.DocumentRequest(
                applicationUuid, account.getUuid(), command.documents()));
        return new Result(account.getUuid(), UUID.fromString(applicationUuid),
                UUID.fromString(application.getStatusToken()), application.getStatus());
    }

    private void requireAvailableEmail(String email) {
        if (accounts.findByEmail(email).isPresent()) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
        }
    }

    public Progress progress(UUID applicationUuid, UUID statusToken) {
        return applications.findByApplicationUuidAndStatusToken(applicationUuid.toString(), statusToken.toString())
                .map(application -> new Progress(application.getStatus(), application.getReasonCode()))
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    public record Command(String email, String password, String name, UUID verificationToken,
                          String registrationType, String registrationNumber, String businessName,
                          String representativeName, LocalDate openingDate, List<OwnerSignupDocument> documents) {
        @Override
        public String toString() {
            return "OwnerSignupCommand";
        }
    }

    public record Result(String operatorUuid, UUID applicationUuid, UUID statusToken, Status status) {
    }

    public record Progress(Status status, String reasonCode) {
    }
}
