package com.smartmail.google;

import com.smartmail.email.EmailService;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/gmail")
public class GmailSyncController {
    private final GmailSyncService syncService;
    private final EmailService emails;

    public GmailSyncController(GmailSyncService syncService, EmailService emails) {
        this.syncService = syncService;
        this.emails = emails;
    }

    @PostMapping("/sync")
    public GmailSyncService.SyncResult syncNow(
            Principal principal,
            @RequestParam(defaultValue = "false") boolean full,
            @RequestParam(defaultValue = "false") boolean loadMore) {
        Long userId = emails.userId(principal.getName());
        return syncService.syncUser(userId, full, loadMore);
    }
}
