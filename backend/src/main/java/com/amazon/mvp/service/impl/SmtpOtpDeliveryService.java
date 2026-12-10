package com.amazon.mvp.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

/** Production OTP transport over the deployment's configured authenticated SMTP relay. */
@Service
@Profile("prod")
@Slf4j
class SmtpOtpDeliveryService {

    private final JavaMailSender mailSender;
    private final String fromAddress;

    SmtpOtpDeliveryService(
            JavaMailSender mailSender,
            @Value("${app.notifications.email.from}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    public void send(String email, String purpose, String code, long expiresInSeconds) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(email);
        message.setSubject("Your Amazon MVP verification code");
        message.setText("Your verification code for " + purpose + " is " + code + ". It expires in "
                + Math.max(1, expiresInSeconds / 60) + " minutes. If you did not request this code, ignore this message.");
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            log.error("OTP email delivery failed purpose={} failureType={}",
                    purpose, exception.getClass().getSimpleName());
            throw exception;
        }
    }
}
