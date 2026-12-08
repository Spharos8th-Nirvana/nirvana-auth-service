package com.nirvana.auth.service;

import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** 운영자 이메일 변경 인증번호 (AUTH-105). 일반 회원 이메일 변경(AUTH-72)과 Redis 키를 나눠 쓴다. */
@Service
class OperatorEmailChangeVerification extends EmailVerificationService {
    OperatorEmailChangeVerification(JavaMailSender mailSender, @Value("${spring.mail.username}") String senderEmail,
                                    EmailVerificationRedisRepository verification) {
        super(mailSender, senderEmail, verification, Purpose.OPERATOR_EMAIL_CHANGE, "NIRVANA 이메일 변경 인증번호");
    }

    void sendChangeCode(String operatorUuid, String email) {
        sendCode(email, key(operatorUuid, email));
    }

    UUID verifyChangeCode(String operatorUuid, String email, String code) {
        return verifyCode(key(operatorUuid, email), code);
    }

    <T> T withVerifiedChange(String operatorUuid, String email, UUID token, Supplier<T> action) {
        return withVerifiedEmail(key(operatorUuid, email), token, action);
    }

    private static String key(String operatorUuid, String email) {
        return operatorUuid + ":" + email;
    }
}
