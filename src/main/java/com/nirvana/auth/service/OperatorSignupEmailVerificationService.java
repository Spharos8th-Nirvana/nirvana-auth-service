package com.nirvana.auth.service;

import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * 사찰 운영자(OWNER) 가입 이메일 인증 (AUTH-59). 일반 가입과 규칙은 같고 Redis 키만 따로 써서
 * 일반 가입 인증 토큰을 운영자 가입에 쓸 수 없다(AUTH-13).
 */
@Service
public class OperatorSignupEmailVerificationService extends EmailVerificationService {

    public OperatorSignupEmailVerificationService(JavaMailSender mailSender,
            @Value("${spring.mail.username}") String senderEmail,
            EmailVerificationRedisRepository verification) {
        super(mailSender, senderEmail, verification, Purpose.OPERATOR_SIGNUP, "NIRVANA 사찰 운영자 가입 인증번호");
    }
}
