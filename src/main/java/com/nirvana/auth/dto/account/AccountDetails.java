package com.nirvana.auth.dto.account;

import java.time.Instant;

import com.nirvana.auth.domain.UserAccount;

public record AccountDetails(
        String uuid,
        String email,
        String phone,
        UserAccount.Gender gender,
        UserAccount.SignupType signupType,
        UserAccount.Status status,
        Instant requiredTermsAgreedAt
) {
}
