package com.nirvana.auth.dto.social;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.NamePolicy;
import com.nirvana.auth.dto.PhoneNumberPolicy;
import com.nirvana.auth.dto.signup.SignupCommand;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SocialSignupRequest(
        @NotNull UUID socialSignupToken,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Pattern(regexp = PhoneNumberPolicy.PATTERN, message = PhoneNumberPolicy.MESSAGE) String phone,
        UserAccount.Gender gender,
        @Pattern(regexp = "[a-zA-Z]{2}") String countryCode,
        @NotNull @AssertTrue Boolean requiredTermsAgreed,
        Boolean emailMarketingAgree,
        Boolean smsMarketingAgree,
        UUID verificationToken
) {

    @JsonIgnore
    @AssertTrue(message = "이름은 선택한 국가의 이름 형식에 맞아야 합니다.")
    public boolean isNameValid() {
        return NamePolicy.matchesCountryRule(name, countryCode);
    }

    @JsonIgnore
    @AssertTrue(message = "지원하는 ISO 국가 코드를 입력해주세요.")
    public boolean isCountryCodeValid() {
        return NamePolicy.isSupportedCountry(countryCode);
    }

    public SignupCommand toCommand() {
        return new SignupCommand(email, null, phone, gender, name, countryCode,
                Boolean.TRUE.equals(emailMarketingAgree), Boolean.TRUE.equals(smsMarketingAgree), verificationToken);
    }

    @Override
    public String toString() {
        return "SocialSignupRequest";
    }
}
