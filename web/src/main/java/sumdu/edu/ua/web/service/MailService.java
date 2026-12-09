package sumdu.edu.ua.web.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import sumdu.edu.ua.core.domain.Book;

import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Надсилання HTML-листів через HTTP API сервісу Resend.
 * Render блокує вихідні SMTP-порти (465/587), тому замість JavaMailSender (Gmail SMTP)
 * лист відправляється звичайним HTTPS-запитом:
 *   POST https://api.resend.com/emails, Authorization: Bearer RESEND_API_KEY,
 *   тіло {"from": ..., "to": [...], "subject": ..., "html": ...}.
 * Шаблони листів, як і раніше, формує FreeMarker (EmailTemplateProcessor).
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final String RESEND_URL = "https://api.resend.com/emails";

    private final EmailTemplateProcessor templateProcessor;
    private final RestTemplate restTemplate;
    private final String apiKey;
    private final String from;
    private final String adminEmail;
    private final String baseUrl;

    public MailService(EmailTemplateProcessor templateProcessor,
                       RestTemplateBuilder restTemplateBuilder,
                       @Value("${mail.resend.api-key:}") String apiKey,
                       @Value("${mail.resend.from}") String from,
                       @Value("${app.mail.admin}") String adminEmail,
                       @Value("${app.base-url:http://localhost:8080}") String baseUrl) {
        this.templateProcessor = templateProcessor;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(10))
                .build();
        this.apiKey = apiKey;
        this.from = from;
        this.adminEmail = adminEmail;
        this.baseUrl = baseUrl;
    }

    /** ЛР7: лист адміністратору про нову книгу. */
    public void sendNewBookEmail(Book book) {
        Map<String, Object> model = new HashMap<>();
        model.put("id", book.getId());
        model.put("title", book.getTitle());
        model.put("author", book.getAuthor());
        model.put("year", book.getPubYear());
        model.put("added", new Date());
        model.put("baseUrl", baseUrl);   // посилання "Переглянути книгу" веде на адресу застосунку (Render)

        String html = templateProcessor.process("new_book.ftl", model);
        sendHtml(adminEmail, "Нова книга в каталозі", html);
    }

    public void sendHtml(String to, String subject, String html) {
        if (apiKey == null || apiKey.isBlank()) {
            // локальний запуск без ключа: застосунок працює, лист лише не відправляється
            log.warn("RESEND_API_KEY is not set, email '{}' to {} was not sent", subject, to);
            return;
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        Map<String, Object> body = Map.of(
                "from", from,
                "to", List.of(to),
                "subject", subject,
                "html", html);

        try {
            ResponseEntity<String> response =
                    restTemplate.postForEntity(RESEND_URL, new HttpEntity<>(body, headers), String.class);
            log.info("Email sent via Resend to {} with subject '{}', status={}, response={}",
                    to, subject, response.getStatusCode().value(), response.getBody());
        } catch (RestClientException e) {
            // 403 від Resend на безкоштовному тарифі: лист можна надсилати лише на власну адресу акаунта
            log.error("Failed to send email via Resend to {}: {}", to, e.getMessage());
            throw new IllegalStateException("Cannot send email", e);
        }
    }
}