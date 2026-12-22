package com.echo.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** Sends over real SMTP to a mail server that lives inside this test. */
class SmtpEmailSenderTest {

    private final GreenMail mailServer = new GreenMail(ServerSetupTest.SMTP.dynamicPort());

    @BeforeEach
    void start() {
        mailServer.start();
    }

    @AfterEach
    void stop() {
        mailServer.stop();
    }

    @Test
    void deliversTheEmail() throws Exception {
        JavaMailSenderImpl mail = new JavaMailSenderImpl();
        mail.setHost("127.0.0.1");
        mail.setPort(mailServer.getSmtp().getPort());

        new SmtpEmailSender(mail, "echo@example.com").send("factory@example.com", "Hello", "Please reply");

        MimeMessage received = mailServer.getReceivedMessages()[0];
        assertThat(received.getAllRecipients()[0].toString()).isEqualTo("factory@example.com");
        assertThat(received.getSubject()).isEqualTo("Hello");
        assertThat(received.getContent().toString()).contains("Please reply");
    }
}
