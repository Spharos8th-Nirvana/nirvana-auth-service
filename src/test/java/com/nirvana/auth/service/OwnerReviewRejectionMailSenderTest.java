package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.nirvana.auth.service.OwnerReviewResultService.OwnerReviewRejected;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

class OwnerReviewRejectionMailSenderTest {
    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final OwnerReviewRejectionMailSender sender = new OwnerReviewRejectionMailSender(
            mail, "auth@example.invalid");
    private final OwnerReviewRejected event = new OwnerReviewRejected(
            UUID.randomUUID(), "operator@example.invalid", "서류 확인 필요");

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void sendsOnlyAfterCommit(boolean commit) {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(TransactionConfiguration.class);
            context.registerBean(OwnerReviewRejectionMailSender.class, () -> sender);
            context.refresh();

            TransactionSynchronizationManager.initSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(true);
            try {
                context.publishEvent(event);
                verifyNoInteractions(mail);
                TransactionSynchronizationUtils.invokeAfterCompletion(
                        TransactionSynchronizationManager.getSynchronizations(),
                        commit ? TransactionSynchronization.STATUS_COMMITTED : TransactionSynchronization.STATUS_ROLLED_BACK);
            } finally {
                TransactionSynchronizationManager.clear();
            }
        }

        if (commit) {
            ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.captor();
            verify(mail).send(message.capture());
            assertThat(message.getValue().getFrom()).isEqualTo("auth@example.invalid");
            assertThat(message.getValue().getTo()).containsExactly(event.email());
            assertThat(message.getValue().getText()).contains(event.reason());
        } else {
            verifyNoInteractions(mail);
        }
    }

    @Test
    void handlesSmtpFailureWithoutRetry() {
        doThrow(new MailSendException("SMTP unavailable")).when(mail).send(any(SimpleMailMessage.class));

        assertThatCode(() -> sender.send(event)).doesNotThrowAnyException();

        verify(mail).send(any(SimpleMailMessage.class));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class TransactionConfiguration {
    }
}