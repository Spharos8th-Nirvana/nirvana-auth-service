package com.nirvana.auth.service;

import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** 비밀번호 재설정 이메일 인증 (AUTH-88). 가입 인증과 Redis 키를 나눠 서로의 인증번호·토큰을 쓸 수 없다. */
@Service
public class PasswordResetEmailVerificationService extends EmailVerificationService {

    public PasswordResetEmailVerificationService(JavaMailSender mailSender,
            @Value("${spring.mail.username}") String senderEmail,
            EmailVerificationRedisRepository verification) {
        super(mailSender, senderEmail, verification, Purpose.PASSWORD_RESET, "NIRVANA 비밀번호 재설정 인증번호");
    }
}
