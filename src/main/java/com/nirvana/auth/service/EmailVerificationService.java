package com.nirvana.auth.service;

import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import java.security.SecureRandom;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * 이메일 인증번호 발송·확인과 인증 토큰 사용. 목적마다 하위 클래스를 두고 Redis 키와 메일 제목을 나눈다.
 * 인증번호는 5분, 토큰은 30분·1회용이며, 1분 재발송 제한과 5회 실패 제한이 있다.
 */
@Slf4j
public abstract class EmailVerificationService {
    private final JavaMailSender mailSender;
    private final String senderEmail;
    private final EmailVerificationRedisRepository verification;
    private final Purpose purpose;
    private final String mailSubject;
    private final SecureRandom random = new SecureRandom();

    protected EmailVerificationService(JavaMailSender mailSender, String senderEmail,
            EmailVerificationRedisRepository verification, Purpose purpose, String mailSubject) {
        this.mailSender = mailSender;
        this.senderEmail = senderEmail;
        this.verification = verification;
        this.purpose = purpose;
        this.mailSubject = mailSubject;
    }

    public void sendCode(String email) {
        sendCode(email, email);
    }

    protected void sendCode(String email, String verificationKey) {
        UUID owner = UUID.randomUUID();
        if (!verification.reserveSend(purpose, verificationKey, owner)) {
            throw new BusinessException(ErrorCode.EMAIL_RESEND_TOO_SOON);
        }

        String code = newCode();
        var message = new SimpleMailMessage();
        message.setFrom(senderEmail);
        message.setTo(email);
        message.setSubject(mailSubject);
        message.setText("인증번호: " + code + "\n5분 이내에 입력해주세요.");
        try {
            mailSender.send(message);
            verification.saveCode(purpose, verificationKey, owner, code);
        } catch (MailException exception) {
            finish(verificationKey, owner, false);
            throw new BusinessException(ErrorCode.EMAIL_DELIVERY_FAILED, exception);
        } catch (BusinessException exception) {
            finish(verificationKey, owner, false);
            throw exception;
        }
    }

    /**
     * 메일을 보내지 않고 발송한 것과 같은 Redis 상태를 남긴다. 아무도 모르는 인증번호를 저장하고 재발송 제한을 건다.
     * 계정 존재 여부를 응답·재발송 제한으로 드러내지 않아야 하는 목적(비밀번호 재설정)에서 쓴다.
     */
    public void recordSendWithoutMail(String email) {
        UUID owner = UUID.randomUUID();
        if (!verification.reserveSend(purpose, email, owner)) {
            throw new BusinessException(ErrorCode.EMAIL_RESEND_TOO_SOON);
        }
        try {
            verification.saveCode(purpose, email, owner, newCode());
        } catch (BusinessException exception) {
            finish(email, owner, false);
            throw exception;
        }
    }

    public UUID verifyCode(String email, String code) {
        UUID token = UUID.randomUUID();
        if (!verification.verifyCode(purpose, email, code, token)) {
            throw new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_CODE);
        }
        return token;
    }

    public void consumeVerification(String email, UUID token) {
        withVerifiedEmail(email, token, () -> null);
    }

    <T> T withVerifiedEmail(String email, UUID token, Supplier<T> action) {
        UUID owner = UUID.randomUUID();
        if (!verification.reserveToken(purpose, email, token, owner)) {
            throw new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN);
        }
        boolean completed = false;
        try {
            T result = action.get();
            completed = true;
            return result;
        } finally {
            finish(email, owner, completed);
        }
    }

    private String newCode() {
        return Integer.toString(100_000 + random.nextInt(900_000));
    }

    private void finish(String email, UUID owner, boolean consumed) {
        try {
            verification.finish(purpose, email, owner, consumed);
        } catch (BusinessException exception) {
            log.warn("Could not finalize email verification in Redis. Lease will expire. purpose={} consumed={}",
                    purpose, consumed);
        }
    }
}
