package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.EmailVerificationRedisRepository;

@EnabledIfEnvironmentVariable(named = "AUTH_TEST_REDIS_PORT", matches = "[0-9]+")
class PasswordResetEmailVerificationServiceTest {
    private final String email = UUID.randomUUID() + "@example.invalid";
    private final JavaMailSender mailer = mock(JavaMailSender.class);
    private LettuceConnectionFactory connection;
    private StringRedisTemplate redis;
    private PasswordResetEmailVerificationService reset;
    private SignupEmailVerificationService signup;

    @BeforeEach
    void connect() {
        connection = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("AUTH_TEST_REDIS_PORT")));
        connection.afterPropertiesSet();
        redis = new StringRedisTemplate(connection);
        var repository = new EmailVerificationRedisRepository(redis);
        reset = new PasswordResetEmailVerificationService(mailer, "sender@example.invalid", repository);
        signup = new SignupEmailVerificationService(mailer, "sender@example.invalid", repository);
    }

    @AfterEach
    void disconnect() {
        try {
            List<String> keys = new ArrayList<>();
            for (String prefix : List.of("auth:signup", "auth:password-reset")) {
                for (String field : List.of("code", "token", "resend", "lease")) {
                    keys.add(key(prefix, field));
                }
            }
            redis.delete(keys);
        } finally {
            connection.destroy();
        }
    }

    @Test
    void sendsResetMailUnderItsOwnKeys() {
        String code = sendCode(reset);

        assertThat(mailSubject()).isEqualTo("NIRVANA 비밀번호 재설정 인증번호");
        assertThat(redis.getExpire(key("auth:password-reset", "code"), TimeUnit.SECONDS)).isBetween(295L, 300L);
        assertThat(redis.hasKey(key("auth:signup", "code"))).isFalse();
        UUID token = reset.verifyCode(email, code);
        assertThat(redis.getExpire(key("auth:password-reset", "token"), TimeUnit.SECONDS)).isBetween(1795L, 1800L);

        reset.consumeVerification(email, token);
        expect(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN, () -> reset.consumeVerification(email, token));
    }

    @Test
    void recordsSendWithoutMailAndAppliesTheSameResendLimit() {
        reset.recordSendWithoutMail(email);

        verify(mailer, never()).send(any(SimpleMailMessage.class));
        assertThat(redis.hasKey(key("auth:password-reset", "code"))).isTrue();
        assertThat(redis.getExpire(key("auth:password-reset", "resend"), TimeUnit.SECONDS)).isBetween(55L, 60L);
        assertThat(redis.hasKey(key("auth:password-reset", "lease"))).isFalse();
        expect(ErrorCode.EMAIL_RESEND_TOO_SOON, () -> reset.recordSendWithoutMail(email));
        expect(ErrorCode.EMAIL_RESEND_TOO_SOON, () -> reset.sendCode(email));
        expect(ErrorCode.INVALID_EMAIL_VERIFICATION_CODE, () -> reset.verifyCode(email, "000000"));
    }

    @Test
    void doesNotAcceptCodesOrTokensFromAnotherPurpose() {
        String signupCode = sendCode(signup);
        expect(ErrorCode.INVALID_EMAIL_VERIFICATION_CODE, () -> reset.verifyCode(email, signupCode));
        UUID signupToken = signup.verifyCode(email, signupCode);
        expect(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN, () -> reset.consumeVerification(email, signupToken));

        String resetCode = sendCode(reset);
        UUID resetToken = reset.verifyCode(email, resetCode);
        expect(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN, () -> signup.consumeVerification(email, resetToken));

        signup.consumeVerification(email, signupToken);
        reset.consumeVerification(email, resetToken);
    }

    private String sendCode(EmailVerificationService service) {
        clearInvocations(mailer);
        service.sendCode(email);
        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailer).send(message.capture());
        return message.getValue().getText().lines().findFirst().orElseThrow().substring("인증번호: ".length());
    }

    private String mailSubject() {
        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailer).send(message.capture());
        return message.getValue().getSubject();
    }

    private String key(String prefix, String field) {
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(email.getBytes(StandardCharsets.UTF_8));
        return prefix + ":{" + encoded + "}:" + field;
    }

    private static void expect(ErrorCode errorCode, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(
                BusinessException.class, error -> assertThat(error.getErrorCode()).isEqualTo(errorCode));
    }
}
