package com.smartmail.ai;

import com.smartmail.email.EmailCategory;
import com.smartmail.email.EmailMessage;
import com.smartmail.email.EmailRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Classifies newly synchronized emails using the FastAPI Gemini service.
 * Failures are logged and never discard synchronized emails.
 */
@Service
public class AiClassificationService {
    private static final Logger log = LoggerFactory.getLogger(AiClassificationService.class);

    private final EmailRepository emails;
    private final AiClient ai;

    public AiClassificationService(EmailRepository emails, AiClient ai) {
        this.emails = emails;
        this.ai = ai;
    }

    public int classifyPendingForUser(Long userId) {
        List<EmailMessage> pending = emails.findTop50ByUserIdAndCategoryIsNullAndAiClassifiedAtIsNullOrderByReceivedAtDesc(userId);
        int classified = 0;
        for (EmailMessage email : pending) {
            if (classifySingle(email)) {
                classified++;
            }
        }
        return classified;
    }

    @Transactional
    public boolean classifySingle(EmailMessage email) {
        if (email.getCategory() != null || email.getAiClassifiedAt() != null) {
            return false;
        }
        try {
            Map<?, ?> result = ai.process("categorize", email, null);
            Object raw = result == null ? null : result.get("category");
            if (raw != null) {
                EmailCategory category = EmailCategory.valueOf(raw.toString().trim().toUpperCase());
                email.setCategory(category);
                email.setAiClassifiedAt(Instant.now());
                emails.save(email);
                return true;
            }
        } catch (Exception ex) {
            log.warn("AI classification skipped for email id {}: {}", email.getId(), ex.getMessage());
        }
        return false;
    }
}
