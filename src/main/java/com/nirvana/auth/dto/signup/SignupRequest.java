package com.nirvana.auth.dto.signup;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.nirvana.auth.dto.PasswordPolicy;
import com.nirvana.auth.dto.PhoneNumberPolicy;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        @NotBlank
        String password,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank String passwordConfirmation,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Pattern(regexp = PhoneNumberPolicy.PATTERN, message = PhoneNumberPolicy.MESSAGE) String phone,
        Gender gender,
        @Pattern(regexp = "[a-zA-Z]{2}", message = "국가 코드는 영문 2자리로 입력해주세요.") String countryCode,
        @NotNull(message = "필수 약관 동의 여부를 입력해주세요.")
        @AssertTrue(message = "필수 약관에 동의해야 가입할 수 있습니다.")
        Boolean requiredTermsAgreed,
        Boolean emailMarketingAgree,
        Boolean smsMarketingAgree,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotNull UUID verificationToken
) {

    private static final Set<String> COUNTRY_CODES = Set.of(Locale.getISOCountries());
    private static final java.util.regex.Pattern INTERNATIONAL_NAME =
            java.util.regex.Pattern.compile("[\\p{L}\\p{M}'’.-]+(?: +[\\p{L}\\p{M}'’.-]+)*");
    private static final java.util.regex.Pattern HANGUL =
            java.util.regex.Pattern.compile("\\p{IsHangul}");

    public SignupRequest {
        emailMarketingAgree = Boolean.TRUE.equals(emailMarketingAgree);
        smsMarketingAgree = Boolean.TRUE.equals(smsMarketingAgree);
    }

    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.LENGTH_MESSAGE)
    public boolean isPasswordLengthValid() {
        return PasswordPolicy.hasValidLength(password);
    }

    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.COMPOSITION_MESSAGE)
    public boolean isPasswordCompositionValid() {
        return PasswordPolicy.hasValidComposition(password);
    }

    @JsonIgnore
    @AssertTrue(message = "이름은 선택한 국가의 이름 형식에 맞아야 합니다.")
    public boolean isNameValid() {
        if (name == null || name.isBlank()) {
            return true;
        }
        if ("KR".equalsIgnoreCase(countryCode)) {
            return name.matches("[가-힣]+");
        }
        return INTERNATIONAL_NAME.matcher(name).matches() && name.codePoints().anyMatch(Character::isLetter)
                && (countryCode == null || !HANGUL.matcher(name).find());
    }

    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.BCRYPT_LIMIT_MESSAGE)
    public boolean isPasswordWithinBcryptLimit() {
        return PasswordPolicy.isWithinBcryptLimit(password);
    }

    @JsonIgnore
    @AssertTrue(message = "비밀번호와 비밀번호 확인이 일치하지 않습니다.")
    public boolean isPasswordConfirmed() {
        return password == null || passwordConfirmation == null || password.equals(passwordConfirmation);
    }

    @JsonIgnore
    @AssertTrue(message = "지원하는 ISO 국가 코드를 입력해주세요.")
    public boolean isCountryCodeValid() {
        return countryCode == null || COUNTRY_CODES.contains(countryCode.toUpperCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return "SignupRequest";
    }

    public enum Gender {
        MALE, FEMALE
    }
}
