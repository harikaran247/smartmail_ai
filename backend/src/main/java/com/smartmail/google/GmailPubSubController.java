package com.smartmail.google;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/gmail/webhook")
public class GmailPubSubController {
    private final GoogleProperties props;
    private final GmailSyncService syncService;
    private final ObjectMapper mapper;

    public GmailPubSubController(GoogleProperties props, GmailSyncService syncService, ObjectMapper mapper) {
        this.props = props;
        this.syncService = syncService;
        this.mapper = mapper;
    }

    @PostMapping("/pubsub")
    public ResponseEntity<Void> receive(
            @RequestParam(required = false) String token,
            @RequestBody(required = false) Map<String, Object> body) {
        String expected = props.getPubsubVerificationToken();
        if (!expected.isBlank()) {
            if (token == null || !MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    token.getBytes(StandardCharsets.UTF_8))) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid Pub/Sub verification token");
            }
        }
        if (body != null && body.get("message") instanceof Map<?, ?> msg && msg.get("data") instanceof String encoded) {
            try {
                String json = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
                Map<?, ?> payload = mapper.readValue(json, Map.class);
                Object email = payload.get("emailAddress");
                if (email != null) {
                    syncService.handlePubSubNotificationAsync(email.toString());
                }
            } catch (Exception ignored) {
                // Acknowledge malformed push notifications so Pub/Sub does not retry endlessly
            }
        }
        return ResponseEntity.noContent().build();
    }
}
