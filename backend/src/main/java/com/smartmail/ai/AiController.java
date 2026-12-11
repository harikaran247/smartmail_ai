package com.smartmail.ai;

import com.smartmail.email.*;
import java.security.Principal;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/emails/{id}/ai")
public class AiController {
    private final EmailService emails;
    private final AiClient ai;

    public AiController(EmailService emails, AiClient ai) {
        this.emails = emails;
        this.ai = ai;
    }

    @PostMapping("/categorize")
    @Transactional
    public Map<?, ?> categorize(Principal p, @PathVariable Long id) {
        var email = emails.owned(p.getName(), id);
        Map<?, ?> result = ai.process("categorize", email, null);
        Object rawCategory = result == null ? null : result.get("category");
        if (rawCategory == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI service returned no category");
        }
        email.setCategory(EmailCategory.valueOf(rawCategory.toString().toUpperCase()));
        email.setAiClassifiedAt(Instant.now());
        return result;
    }

    @PostMapping("/summarize")
    public Map<?, ?> summarize(Principal p, @PathVariable Long id) {
        return ai.process("summarize", emails.owned(p.getName(), id), null);
    }

    @PostMapping("/priority")
    @Transactional
    public Map<?, ?> priority(Principal p, @PathVariable Long id) {
        var email = emails.owned(p.getName(), id);
        Map<?, ?> result = ai.process("priority", email, null);
        Object rawPriority = result == null ? null : result.get("priority");
        Object rawReason = result == null ? null : result.get("reason");
        if (rawPriority == null || rawReason == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI service returned incomplete priority data");
        }
        String reason = rawReason.toString();
        if (reason.length() > 500) reason = reason.substring(0, 500);
        email.setPriority(EmailPriority.valueOf(rawPriority.toString().toUpperCase()), reason);
        return result;
    }

    @PostMapping("/reply")
    public Map<?, ?> reply(Principal p, @PathVariable Long id, @RequestParam(defaultValue = "professional") String tone) {
        if (!java.util.Set.of("professional", "friendly", "formal").contains(tone)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported tone");
        }
        return ai.process("reply", emails.owned(p.getName(), id), tone);
    }
}
