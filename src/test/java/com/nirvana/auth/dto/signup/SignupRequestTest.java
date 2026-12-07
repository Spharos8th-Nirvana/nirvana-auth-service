package com.nirvana.auth.dto.signup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import tools.jackson.databind.json.JsonMapper;

class SignupRequestTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final String PASSWORD = "Valid passphrase1!";

    @AfterAll
    static void closeValidatorFactory() {
        FACTORY.close();
    }

    @Test
    void acceptsValidInputAndDefaultsOmittedMarketingConsentToFalse() {
        var mapper = JsonMapper.builder().build();
        var request = mapper.readValue("""
            {
              "email": "example@example.invalid",
              "password": "Valid passphrase1!",
              "passwordConfirmation": "Valid passphrase1!",
              "name": "Example",
              "phone": "01000000000",
              "requiredTermsAgreed": true, "verificationToken": "00000000-0000-4000-8000-000000000001"
            }
            """, SignupRequest.class);

        assertThat(FACTORY.getValidator().validate(request)).isEmpty();
        assertThat(request.emailMarketingAgree()).isFalse();
        assertThat(request.smsMarketingAgree()).isFalse();
        assertThat(mapper.writeValueAsString(request)).doesNotContain("password", PASSWORD);
        assertThat(request.toString()).doesNotContain(PASSWORD);
    }

    @Test
    void rejectsMissingOrMalformedFields() {
        var request = new SignupRequest("invalid", null, null, " ", "phone", null, "KOR",
                null, false, false, null);

        assertThat(FACTORY.getValidator().validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("email", "password", "passwordConfirmation", "name",
                        "phone", "countryCode", "requiredTermsAgreed", "verificationToken");
    }

    @Test
    void rejectsMismatchedPasswordsAndMissingConsent() {
        var request = request(PASSWORD, "another passphrase", false);

        assertThat(FACTORY.getValidator().validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder("passwordConfirmed", "requiredTermsAgreed");
    }

    @Test
    void validatesPasswordCharacterCountAndBcryptByteLimitSeparately() {
        String maxBytes = "Aa1!" + "가".repeat(22) + "aa";
        String overMaxBytes = "Aa1!" + "가".repeat(23);
        assertThat(FACTORY.getValidator().validate(passwordRequest("Aa1!" + "a".repeat(4)))).isEmpty();
        assertThat(FACTORY.getValidator().validate(passwordRequest("Aa1!" + "a".repeat(60)))).isEmpty();
        assertThat(FACTORY.getValidator().validate(passwordRequest(maxBytes))).isEmpty();

        assertThat(FACTORY.getValidator().validate(passwordRequest("Aa1!" + "a".repeat(3))))
                .extracting(ConstraintViolation::getMessage).containsExactly("비밀번호는 8~64자여야 합니다.");
        assertThat(FACTORY.getValidator().validate(passwordRequest("Aa1!" + "a".repeat(61))))
                .extracting(ConstraintViolation::getMessage).containsExactly("비밀번호는 8~64자여야 합니다.");
        assertThat(FACTORY.getValidator().validate(passwordRequest(overMaxBytes)))
                .extracting(ConstraintViolation::getMessage).containsExactly("비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "lowercase-pass1!",
            "UPPERCASE-PASS1!",
            "MissingNumber!aa",
            "MissingSymbol123",
            "UnlistedSymbol1?"
    })
    void acceptsPasswordsWithThreeCharacterTypes(String password) {
        assertThat(FACTORY.getValidator().validate(passwordRequest(password))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"lowercase1", "UPPERCASE!", "lowercase?"})
    void rejectsPasswordsWithFewerThanThreeCharacterTypes(String password) {
        assertThat(FACTORY.getValidator().validate(passwordRequest(password)))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("passwordCompositionValid");
    }

    @ParameterizedTest
    @ValueSource(strings = {"01012345678", "0101234567", "0111234567", "0161234567", "0171234567",
            "0181234567", "01912345678"})
    void acceptsDomesticMobileNumbers(String phone) {
        assertThat(FACTORY.getValidator().validate(phoneRequest(phone))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"+821012345678", "821012345678", "010-1234-5678", "010 1234 5678",
            "0121234567", "0212345678", "010123456", "010123456789", "12345"})
    void rejectsNonDomesticOrFormattedPhoneNumbers(String phone) {
        assertThat(FACTORY.getValidator().validate(phoneRequest(phone)))
                .extracting(violation -> violation.getPropertyPath().toString(), ConstraintViolation::getMessage)
                .containsExactly(tuple("phone",
                        "휴대전화 번호는 01X로 시작하는 숫자 10~11자리로 입력해주세요."));
    }

    @Test
    void appliesCountrySpecificNameRules() {
        assertThat(nameRequest("홍길동", "kr").isNameValid()).isTrue();
        assertThat(nameRequest("홍 길동", "KR").isNameValid()).isFalse();
        assertThat(nameRequest("José O’Neill Jr.", "US").isNameValid()).isTrue();
        assertThat(nameRequest("홍길동", "US").isNameValid()).isFalse();
        assertThat(nameRequest("Example1", null).isNameValid()).isFalse();
        assertThat(nameRequest("Example😀", "US").isNameValid()).isFalse();
    }

    private static SignupRequest nameRequest(String name, String countryCode) {
        return new SignupRequest("example@example.invalid", PASSWORD, PASSWORD, name,
                "01000000000", null, countryCode, true, false, false, UUID.randomUUID());
    }

    private static SignupRequest phoneRequest(String phone) {
        return new SignupRequest("example@example.invalid", PASSWORD, PASSWORD, "Example",
                phone, null, null, true, false, false, UUID.randomUUID());
    }

    private static SignupRequest passwordRequest(String password) {
        return request(password, password, true);
    }

    private static SignupRequest request(String password, String passwordConfirmation, boolean agreed) {
        return new SignupRequest("example@example.invalid", password, passwordConfirmation,
                "Example", "01000000000", null, null, agreed, false, false, UUID.randomUUID());
    }
}
