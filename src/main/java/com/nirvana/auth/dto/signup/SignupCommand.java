package com.nirvana.auth.dto.signup;

import java.util.UUID;

import com.nirvana.auth.domain.UserAccount;

public record SignupCommand(String email, String password, String phone, UserAccount.Gender gender, String name,
                            String countryCode, boolean emailMarketingAgree, boolean smsMarketingAgree,
                            UUID verificationToken) {
    @Override
    public String toString() {
        return "SignupCommand";
    }
}
