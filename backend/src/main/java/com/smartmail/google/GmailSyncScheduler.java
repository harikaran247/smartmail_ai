package com.smartmail.google;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GmailSyncScheduler {
    private static final Logger log = LoggerFactory.getLogger(GmailSyncScheduler.class);

    private final GoogleAccountRepository googleAccounts;
    private final GmailSyncStateRepository syncStates;
    private final GmailSyncService syncService;

    public GmailSyncScheduler(
            GoogleAccountRepository googleAccounts,
            GmailSyncStateRepository syncStates,
            GmailSyncService syncService) {
        this.googleAccounts = googleAccounts;
        this.syncStates = syncStates;
        this.syncService = syncService;
    }

    @Scheduled(fixedDelayString = "${app.google.sync-interval-ms:600000}", initialDelay = 60000)
    public void periodicSyncAndWatchRenewal() {
        Instant cutoff = Instant.now().plus(24, ChronoUnit.HOURS);
        for (GmailSyncState state : syncStates.findByWatchExpirationBefore(cutoff)) {
            syncService.renewWatchIfNeeded(state.getUser().getId());
        }
        for (GoogleAccount account : googleAccounts.findAll()) {
            try {
                syncService.syncUser(account.getUser().getId(), false, false);
            } catch (Exception ex) {
                log.debug("Scheduled fallback sync skipped for user {}: {}", account.getUser().getId(), ex.getMessage());
            }
        }
    }
}
