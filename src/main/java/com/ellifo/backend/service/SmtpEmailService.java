package com.ellifo.backend.service;

import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SmtpEmailService implements EmailService {
  private final JavaMailSender mailSender;

  @Value("${spring.mail.username:}")
  private String from;

  @Value("${spring.mail.password:}")
  private String password;

  @Value("${spring.mail.host:smtp.gmail.com}")
  private String host;

  @Value("${spring.mail.port:587}")
  private int port;

  @Override
  public void sendHtml(String to, String subject, String html) {
    if (from == null || from.isBlank())
      throw new IllegalStateException("Configure spring.mail.username/password");
    try {
      if (mailSender instanceof org.springframework.mail.javamail.JavaMailSenderImpl impl) {
        impl.setHost(host);
        impl.setPort(port);
        impl.setUsername(from);
        impl.setPassword(password);
      }
      var message = mailSender.createMimeMessage();
      var helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
      helper.setFrom(from);
      helper.setTo(to);
      helper.setSubject(subject);
      helper.setText(html, true);
      mailSender.send(message);
    } catch (Exception error) {
      throw new IllegalStateException("Email could not be sent to " + to, error);
    }
  }
}
