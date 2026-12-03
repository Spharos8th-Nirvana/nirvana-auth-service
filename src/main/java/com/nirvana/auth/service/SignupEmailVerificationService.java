package com.nirvana.auth.service;

import com.nirvana.auth.repository.EmailVerificationRedisRepository;
import com.nirvana.auth.repository.EmailVerificationRedisRepository.Purpose;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** 가입 이메일 인증 (AUTH-08~13). */
@Service
public class SignupEmailVerificationService extends EmailVerificationService {

    public SignupEmailVerificationService(JavaMailSender mailSender,
            @Value("${spring.mail.username}") String senderEmail,
            EmailVerificationRedisRepository verification) {
        super(mailSender, senderEmail, verification, Purpose.SIGNUP, "NIRVANA 회원가입 인증번호");
    }
}
