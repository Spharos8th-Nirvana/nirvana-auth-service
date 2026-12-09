package com.nirvana.auth.service;

import java.util.UUID;
import java.util.function.Supplier;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.dto.signup.SignupCommand;
import com.nirvana.auth.dto.signup.SignupResult;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.SocialAccountRepository;
import com.nirvana.auth.repository.SocialOAuthRedisRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SocialSignupService {

    private final SocialOAuthRedisRepository proofs;
    private final SocialAccountRepository socialAccounts;
    private final UserAccountService accounts;
    private final SignupEmailVerificationService verification;

    public SignupResult signup(UUID token, SignupCommand command) {
        var proof = proofs.getSignup(token);
        requireAvailableIdentity(command.email(), proof);
        Supplier<SignupResult> register = () -> {
            proofs.consumeSignup(token);
            return accounts.registerSocial(command, proof.provider(), proof.identity().subject());
        };
        try {
            boolean acceptsProviderEmail = proof.provider() == SocialProvider.NAVER || proof.identity().emailVerified();
            if (acceptsProviderEmail && command.email().equals(proof.identity().email())) {
                return register.get();
            }
            if (command.verificationToken() == null) {
                throw new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN);
            }
            return verification.withVerifiedEmail(command.email(), command.verificationToken(), register);
        } catch (DataIntegrityViolationException exception) {
            requireAvailableIdentity(command.email(), proof);
            throw exception;
        }
    }

    private void requireAvailableIdentity(String email, SocialOAuthRedisRepository.SignupProof proof) {
        if (socialAccounts.findAccountUuid(proof.provider(), proof.identity().subject()).isPresent()) {
            throw new BusinessException(ErrorCode.INVALID_SOCIAL_SIGNUP_TOKEN);
        }
        if (!accounts.isEmailAvailable(email)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
        }
    }
}
