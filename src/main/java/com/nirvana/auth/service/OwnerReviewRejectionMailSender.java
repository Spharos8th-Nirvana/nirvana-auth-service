package com.nirvana.auth.service;

import com.nirvana.auth.service.OwnerReviewResultService.OwnerReviewRejected;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
class OwnerReviewRejectionMailSender {
    private final JavaMailSender mailSender;
    private final String senderEmail;

    OwnerReviewRejectionMailSender(JavaMailSender mailSender, @Value("${spring.mail.username}") String senderEmail) {
        this.mailSender = mailSender;
        this.senderEmail = senderEmail;
    }

    @TransactionalEventListener
    void send(OwnerReviewRejected event) {
        var message = new SimpleMailMessage();
        message.setFrom(senderEmail);
        message.setTo(event.email());
        message.setSubject("NIRVANA 운영자 가입 심사 결과");
        String text = "운영자 가입 신청이 반려되었습니다.";
        if (event.reason() != null && !event.reason().isBlank()) {
            text += "\n\n반려 사유: " + event.reason();
        }
        message.setText(text);
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            log.error("Owner review rejection email delivery failed. eventId={}", event.eventId());
        }
    }
}