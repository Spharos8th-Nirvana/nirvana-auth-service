package com.nirvana.auth.service;

import com.nirvana.auth.domain.OutboxEvent;
import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.repository.SocialAccountRepository;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.account.AccountDetails;
import com.nirvana.auth.dto.account.UpdateMyAccountCommand;
import com.nirvana.auth.dto.event.EventEnvelope;
import com.nirvana.auth.dto.event.ProfileCreationRequested;
import com.nirvana.auth.dto.signup.SignupCommand;
import com.nirvana.auth.dto.signup.SignupResult;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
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
    private static final String PROFILE_CREATED = "ProfileCreated";

    private final UserAccountRepository accounts;
    private final MarketingConsentService marketingConsents;
    private final OutboxEventRepository outbox;
    private final ProcessedEventRepository processedEvents;
    private final ObjectMapper json;
    private final PasswordEncoder passwordEncoder;
    private final SocialAccountRepository socialAccounts;

    @Transactional(timeout = 30)
    public SignupResult register(SignupCommand command) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        UserAccount account = UserAccount.generalBuilder()
                .email(command.email())
                .passwordHash(passwordEncoder.encode(command.password()))
                .phone(command.phone())
                .gender(command.gender())
                .requiredTermsAgreedAt(now)
                .build();
        return persistRegistration(command, account, now);
    }

    private SignupResult persistRegistration(SignupCommand command, UserAccount account, LocalDateTime now) {
        accounts.save(account);
        marketingConsents.recordSignup(account, command.emailMarketingAgree(), command.smsMarketingAgree(), now);

        String countryCode = command.countryCode() == null ? null : command.countryCode().toUpperCase(Locale.ROOT);
        var event = EventEnvelope.of(ProfileCreationRequested.TYPE, ProfileCreationRequested.SCHEMA_VERSION,
                now.toInstant(ZoneOffset.UTC),
                new ProfileCreationRequested(account.getUuid(), command.name().strip(), countryCode));
        outbox.save(new OutboxEvent(event.eventId(), "USER", account.getUuid(), event.eventType(),
                json.writeValueAsString(event), now));
        return new SignupResult(account.getUuid(), account.getStatus());
    }

    @Transactional(timeout = 30)
    public SignupResult registerSocial(SignupCommand command, SocialProvider provider, String subject) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        var account = UserAccount.social(command.email(), command.phone(), command.gender(), now);
        var result = persistRegistration(command, account, now);
        socialAccounts.insert(UUID.randomUUID().toString(), account.getUuid(), provider, subject);
        return result;
    }

    public Optional<AccountDetails> findAccount(String uuid) {
        return accounts.findByUuid(uuid).map(UserAccountService::toDetails);
    }

    /**
     * 로그인한 회원 본인의 계정 (AUTH-71). 계정이 없거나 탈퇴 완료(WITHDRAWN)면 401 UNAUTHORIZED.
     */
    public AccountDetails getMyAccount(String uuid) {
        return findAccount(uuid)
                .filter(account -> account.status() != UserAccount.Status.WITHDRAWN)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    /**
     * 휴대전화와 성별을 통째로 바꾼다 (AUTH-73, 결정 38). 인증·중복 검사는 하지 않는다(AUTH-06).
     * 계정이 없거나 탈퇴 완료(WITHDRAWN)면 401 UNAUTHORIZED.
     */
    @Transactional
    public AccountDetails updateMyAccount(String uuid, UpdateMyAccountCommand command) {
        UserAccount account = accounts.findByUuidForUpdate(uuid)
                .filter(found -> found.getStatus() != UserAccount.Status.WITHDRAWN)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        account.changeContact(command.phone(), command.gender());
        return toDetails(account);
    }

    private static AccountDetails toDetails(UserAccount account) {
        return new AccountDetails(account.getUuid(), account.getEmail(), account.getPhone(), account.getGender(),
                account.getSignupType(), account.getStatus(),
                account.getRequiredTermsAgreedAt().toInstant(ZoneOffset.UTC));
    }

    /**
     * Member의 ProfileCreated를 반영한다. eventId를 processedEvents에 같은 트랜잭션으로 기록해 한 번만 반영하고,
     * eventId가 없는 이전 형식은 기록 없이 반영한다. 상태 전환은 PENDING_REGISTRATION일 때만 일어난다 (AUTH-19 ④).
     */
    @Transactional
    public void activateRegistration(UUID eventId, UUID userUuid) {
        if (eventId != null && processedEvents.markProcessed(eventId.toString(), PROFILE_CREATED,
                LocalDateTime.now(ZoneOffset.UTC)) == 0) {
            return;
        }
        accounts.updateStatus(userUuid.toString(), UserAccount.Status.PENDING_REGISTRATION, UserAccount.Status.ACTIVE);
    }

    public boolean isEmailAvailable(String email) {
        return !accounts.existsByEmailActive(email);
    }
}
