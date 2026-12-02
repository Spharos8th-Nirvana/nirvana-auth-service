package com.nirvana.auth.service;

import com.nirvana.auth.domain.OutboxEvent;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.account.AccountDetails;
import com.nirvana.auth.dto.event.ProfileCreationRequested;
import com.nirvana.auth.dto.signup.SignupCommand;
import com.nirvana.auth.dto.signup.SignupResult;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserAccountService {
    private final UserAccountRepository accounts;
    private final OutboxEventRepository outbox;
    private final ObjectMapper json;
    private final PasswordEncoder passwordEncoder;

    @Transactional(timeout = 30)
    public SignupResult register(SignupCommand command) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        UserAccount account = UserAccount.generalBuilder()
                .email(command.email())
                .passwordHash(passwordEncoder.encode(command.password()))
                .phone(command.phone())
                .requiredTermsAgreedAt(now)
                .build();
        accounts.save(account);

        String countryCode = command.countryCode() == null ? null : command.countryCode().toUpperCase(Locale.ROOT);
        var event = new ProfileCreationRequested(UUID.randomUUID().toString(), ProfileCreationRequested.TYPE,
                account.getUuid(), command.name().strip(), countryCode);
        outbox.save(new OutboxEvent(event.eventId(), "USER", event.userUuid(), event.eventType(),
                json.writeValueAsString(event), now));
        return new SignupResult(account.getUuid(), account.getStatus());
    }

    public Optional<AccountDetails> findAccount(String uuid) {
        return accounts.findByUuid(uuid)
                .map(account -> new AccountDetails(account.getUuid(), account.getEmail(), account.getPhone(),
                        account.getSignupType(), account.getStatus(),
                        account.getRequiredTermsAgreedAt().toInstant(ZoneOffset.UTC)));
    }

    /**
     * 로그인한 회원 본인의 계정 (AUTH-71). 계정이 없거나 탈퇴 완료(WITHDRAWN)면 401 UNAUTHORIZED.
     */
    public AccountDetails getMyAccount(String uuid) {
        return findAccount(uuid)
                .filter(account -> account.status() != UserAccount.Status.WITHDRAWN)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    @Transactional
    public void activateRegistration(UUID userUuid) {
        accounts.updateStatus(userUuid.toString(), UserAccount.Status.PENDING_REGISTRATION, UserAccount.Status.ACTIVE);
    }

    public boolean isEmailAvailable(String email) {
        return !accounts.existsByEmailActive(email);
    }
}
