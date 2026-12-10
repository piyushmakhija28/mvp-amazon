package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doThrow;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
@DisplayName("SMTP OTP delivery unit tests")
class SmtpOtpDeliveryServiceUnitTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    @DisplayName("should send the code to the recipient without exposing it in application state")
    void shouldSendShortLivedOtpMessage() {
        SmtpOtpDeliveryService service = new SmtpOtpDeliveryService(mailSender, "no-reply@example.test");

        service.send("buyer@example.test", "sign in", "123456", 300);

        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        then(mailSender).should().send(message.capture());
        assertThat(message.getValue().getFrom()).isEqualTo("no-reply@example.test");
        assertThat(message.getValue().getTo()).containsExactly("buyer@example.test");
        assertThat(message.getValue().getText()).contains("sign in", "123456", "5 minutes");
    }

    @Test
    @DisplayName("should return a temporary delivery failure when SMTP rejects a message")
    void shouldExposeSmtpFailureForOutboxRetry() {
        doThrow(new MailSendException("relay unavailable")).when(mailSender).send(any(SimpleMailMessage.class));
        SmtpOtpDeliveryService service = new SmtpOtpDeliveryService(mailSender, "no-reply@example.test");

        assertThatThrownBy(() -> service.send("buyer@example.test", "payment verification", "654321", 300))
                .isInstanceOf(MailSendException.class)
                .hasMessageContaining("relay unavailable");
    }
}
