package com.nirvana.auth.service;

import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
class EmailChangeVerification extends EmailVerificationService {
    EmailChangeVerification(JavaMailSender mailSender, @Value("${spring.mail.username}") String senderEmail,
                            EmailVerificationRedisRepository verification) {
        super(mailSender, senderEmail, verification, Purpose.EMAIL_CHANGE, "NIRVANA 이메일 변경 인증번호");
    }

    void sendChangeCode(String userUuid, String email) {
        sendCode(email, key(userUuid, email));
    }

    UUID verifyChangeCode(String userUuid, String email, String code) {
        return verifyCode(key(userUuid, email), code);
    }

    <T> T withVerifiedChange(String userUuid, String email, UUID token, Supplier<T> action) {
        return withVerifiedEmail(key(userUuid, email), token, action);
    }

    private static String key(String userUuid, String email) {
        return userUuid + ":" + email;
    }
}
