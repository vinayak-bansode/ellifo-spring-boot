package com.ellifo.backend.component;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import com.ellifo.backend.service.EmailService;

@Component
@RequiredArgsConstructor
public class EmailComponent {
  private final EmailService emailService;
  private final SpringTemplateEngine templateEngine;

  public void send(String to, String subject, String templateName, Map<String, Object> data)
      throws jakarta.mail.MessagingException {
    Context context = new Context();
    context.setVariables(data);
    String html = templateEngine.process(templateName, context);

    emailService.sendHtml(to, subject, html);
  }
}
