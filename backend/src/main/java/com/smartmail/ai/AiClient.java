package com.smartmail.ai;

import com.smartmail.email.EmailMessage;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.jsoup.Jsoup;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AiClient {
    private static final int MAX_AI_BODY_CHARS = 20000;

    private final RestClient client;
    private final String key;

    public AiClient(@Value("${app.ai.url}") String url, @Value("${app.ai.key}") String key) {
        var requestFactory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        this.client = RestClient.builder().baseUrl(url).requestFactory(requestFactory).build();
        this.key = key;
    }

    public Map<?, ?> process(String operation, EmailMessage email, String tone) {
        String subject = nonBlank(email.getSubject(), "(No subject)", 255);
        String sender = nonBlank(email.getSender(), "unknown", 190);
        String recipient = nonBlank(email.getRecipient(), "me", 190);
        String body = prepareBody(email);

        try {
            return client.post()
                    .uri("/api/ai/" + operation)
                    .header("X-Service-Key", key)
                    .body(Map.of(
                            "subject", subject,
                            "sender", sender,
                            "recipient", recipient,
                            "body", body,
                            "tone", tone == null ? "professional" : tone))
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "AI service error (" + ex.getStatusCode().value() + ")");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "AI service is unavailable or timed out");
        }
    }

    private static String prepareBody(EmailMessage email) {
        String text = email.getBody();
        if ((text == null || text.isBlank()) && email.getBodyHtml() != null) {
            text = Jsoup.parse(email.getBodyHtml()).text();
        }
        if (text == null || text.isBlank()) {
            text = email.getSnippet();
        }
        if (text == null || text.isBlank()) {
            text = email.getSubject();
        }
        return nonBlank(text, "(Empty)", MAX_AI_BODY_CHARS);
    }

    private static String nonBlank(String value, String fallback, int max) {
        String clean = (value == null || value.isBlank()) ? fallback : value.trim();
        return clean.length() <= max ? clean : clean.substring(0, max);
    }
}
