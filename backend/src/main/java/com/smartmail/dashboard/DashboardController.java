package com.smartmail.dashboard;

import com.smartmail.email.*;
import java.security.Principal;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final EmailRepository emails;
    private final EmailService service;
    public DashboardController(EmailRepository emails, EmailService service) { this.emails = emails; this.service = service; }
    @GetMapping public Map<String,Object> get(Principal p) {
        Long userId = service.userId(p.getName());
        var categories = new java.util.LinkedHashMap<String,Long>();
        for (EmailCategory category : EmailCategory.values()) categories.put(category.name(), emails.countByUserIdAndCategory(userId, category));
        return Map.of("total", emails.countByUserId(userId), "unread", emails.countByUserIdAndReadFalse(userId),
                "read", emails.countByUserIdAndReadTrue(userId), "starred", emails.countByUserIdAndStarredTrue(userId),
                "categories", categories, "recent", emails.findTop8ByUserIdOrderByReceivedAtDesc(userId).stream().map(EmailDtos.EmailResponse::from).toList());
    }
}
