package com.smartmail.google;

import com.google.api.services.gmail.model.*;
import com.smartmail.ai.AiClassificationService;
import com.smartmail.email.*;
import com.smartmail.user.AppUser;
import com.smartmail.user.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class GmailSyncService {
    private static final Logger log = LoggerFactory.getLogger(GmailSyncService.class);

    private final GoogleProperties props;
    private final GoogleOAuthService oauth;
    private final GmailApiClient gmail;
    private final GmailMessageParser parser;
    private final GoogleAccountRepository googleAccounts;
    private final GmailSyncStateRepository syncStates;
    private final EmailRepository emails;
    private final EmailAttachmentRepository attachments;
    private final UserRepository users;
    private final AiClassificationService aiClassifier;
    private final TransactionTemplate tx;
    private final ConcurrentHashMap<Long, ReentrantLock> userLocks = new ConcurrentHashMap<>();

    public GmailSyncService(
            GoogleProperties props,
            GoogleOAuthService oauth,
            GmailApiClient gmail,
            GmailMessageParser parser,
            GoogleAccountRepository googleAccounts,
            GmailSyncStateRepository syncStates,
            EmailRepository emails,
            EmailAttachmentRepository attachments,
            UserRepository users,
            AiClassificationService aiClassifier,
            TransactionTemplate tx) {
        this.props = props;
        this.oauth = oauth;
        this.gmail = gmail;
        this.parser = parser;
        this.googleAccounts = googleAccounts;
        this.syncStates = syncStates;
        this.emails = emails;
        this.attachments = attachments;
        this.users = users;
        this.aiClassifier = aiClassifier;
        this.tx = tx;
    }

    public record SyncResult(String status, int imported, int updated, int classified, boolean hasMore) {}

    @Async
    @EventListener
    public void onGmailConnected(GmailConnectedEvent event) {
        try {
            syncUser(event.userId(), false, false);
        } catch (Exception ex) {
            log.warn("Background initial Gmail sync failed for user {}: {}", event.userId(), ex.getMessage());
        }
    }

    @Async
    public void handlePubSubNotificationAsync(String emailAddress) {
        if (emailAddress == null || emailAddress.isBlank()) return;
        googleAccounts.findByGoogleEmailIgnoreCase(emailAddress.trim()).ifPresent(account -> {
            try {
                syncUser(account.getUser().getId(), false, false);
            } catch (Exception ex) {
                log.warn("Pub/Sub triggered sync failed for {}: {}", emailAddress, ex.getMessage());
            }
        });
    }

    public SyncResult syncUser(Long userId, boolean forceFull, boolean loadNextPage) {
        ReentrantLock lock = userLocks.computeIfAbsent(userId, id -> new ReentrantLock());
        if (!lock.tryLock()) {
            return new SyncResult("SYNCING", 0, 0, 0, hasMorePages(userId));
        }
        try {
            if (googleAccounts.findByUserId(userId).isEmpty()) {
                return new SyncResult("NOT_CONNECTED", 0, 0, 0, false);
            }
            markStatus(userId, SyncStatus.SYNCING, null);

            String accessToken = oauth.getValidAccessToken(userId);
            Profile profile = gmail.getProfile(accessToken);
            String profileHistoryId = profile.getHistoryId() != null ? profile.getHistoryId().toString() : null;

            GmailSyncState state = getOrCreateState(userId);
            int[] counts = new int[2]; // [imported, updated]

            if (loadNextPage && state.getNextPageToken() != null && !state.getNextPageToken().isBlank()) {
                String next = syncPage(userId, accessToken, state.getNextPageToken(), counts);
                state.setNextPageToken(next);
            } else if (!forceFull && state.getHistoryId() != null && !state.getHistoryId().isBlank()) {
                try {
                    String latestHistory = syncFromHistory(userId, accessToken, state.getHistoryId(), counts);
                    state.setHistoryId(latestHistory != null ? latestHistory : profileHistoryId);
                } catch (GmailApiClient.HistoryExpiredException expired) {
                    log.info("Gmail history expired for user {}, falling back to initial page sync", userId);
                    String next = syncPage(userId, accessToken, null, counts);
                    state.setNextPageToken(next);
                    if (profileHistoryId != null) state.setHistoryId(profileHistoryId);
                }
            } else {
                String next = syncPage(userId, accessToken, null, counts);
                state.setNextPageToken(next);
                if (profileHistoryId != null) state.setHistoryId(profileHistoryId);
            }

            ensureWatchIfConfigured(accessToken, state);

            state.setLastSyncedAt(Instant.now());
            state.setSyncStatus(SyncStatus.IDLE);
            state.setLastError(null);
            syncStates.save(state);

            int classified = aiClassifier.classifyPendingForUser(userId);
            return new SyncResult("IDLE", counts[0], counts[1], classified, state.getNextPageToken() != null);
        } catch (GmailApiClient.GmailQuotaException quotaEx) {
            markStatus(userId, SyncStatus.ERROR, quotaEx.getMessage());
            throw quotaEx;
        } catch (Exception ex) {
            String message = ex.getMessage() != null ? ex.getMessage() : "Gmail sync failed";
            if (message.length() > 500) message = message.substring(0, 500);
            markStatus(userId, SyncStatus.ERROR, message);
            throw ex;
        } finally {
            lock.unlock();
        }
    }

    public void renewWatchIfNeeded(Long userId) {
        if (!props.isPubsubConfigured()) return;
        ReentrantLock lock = userLocks.computeIfAbsent(userId, id -> new ReentrantLock());
        if (!lock.tryLock()) return;
        try {
            String accessToken = oauth.getValidAccessToken(userId);
            GmailSyncState state = getOrCreateState(userId);
            ensureWatchIfConfigured(accessToken, state);
            syncStates.save(state);
        } catch (Exception ex) {
            log.warn("Failed to renew Gmail watch for user {}: {}", userId, ex.getMessage());
        } finally {
            lock.unlock();
        }
    }

    private String syncPage(Long userId, String accessToken, String pageToken, int[] counts) {
        ListMessagesResponse res = gmail.listMessages(accessToken, pageToken, props.getSyncMaxResults());
        List<Message> stubs = res.getMessages();
        if (stubs != null) {
            for (Message stub : stubs) {
                upsertFromGmail(userId, accessToken, stub.getId(), counts);
            }
        }
        return res.getNextPageToken();
    }

    private String syncFromHistory(Long userId, String accessToken, String startHistoryId, int[] counts) {
        Set<String> touchedIds = new LinkedHashSet<>();
        Set<String> deletedIds = new LinkedHashSet<>();
        String latestHistoryId = startHistoryId;
        String pageToken = null;

        do {
            ListHistoryResponse res = gmail.listHistory(accessToken, startHistoryId, pageToken);
            if (res.getHistoryId() != null) {
                latestHistoryId = res.getHistoryId().toString();
            }
            if (res.getHistory() != null) {
                for (History h : res.getHistory()) {
                    if (h.getMessagesAdded() != null) {
                        h.getMessagesAdded().forEach(m -> touchedIds.add(m.getMessage().getId()));
                    }
                    if (h.getLabelsAdded() != null) {
                        h.getLabelsAdded().forEach(m -> touchedIds.add(m.getMessage().getId()));
                    }
                    if (h.getLabelsRemoved() != null) {
                        h.getLabelsRemoved().forEach(m -> touchedIds.add(m.getMessage().getId()));
                    }
                    if (h.getMessagesDeleted() != null) {
                        h.getMessagesDeleted().forEach(m -> deletedIds.add(m.getMessage().getId()));
                    }
                }
            }
            pageToken = res.getNextPageToken();
        } while (pageToken != null);

        deletedIds.forEach(id -> tx.executeWithoutResult(s ->
                emails.findByUserIdAndGmailMessageId(userId, id).ifPresent(emails::delete)));

        touchedIds.removeAll(deletedIds);
        for (String id : touchedIds) {
            upsertFromGmail(userId, accessToken, id, counts);
        }
        return latestHistoryId;
    }

    private void upsertFromGmail(Long userId, String accessToken, String gmailMessageId, int[] counts) {
        Optional<Message> msgOpt = gmail.getMessage(accessToken, gmailMessageId);
        if (msgOpt.isEmpty()) return;

        GmailMessageParser.ParsedMessage parsed = parser.parse(msgOpt.get());
        tx.executeWithoutResult(status -> {
            Optional<EmailMessage> existingOpt = emails.findByUserIdAndGmailMessageId(userId, parsed.gmailMessageId());
            if (existingOpt.isPresent()) {
                EmailMessage existing = existingOpt.get();
                existing.setRead(parsed.read());
                existing.setStarred(parsed.starred());
                existing.setArchived(parsed.archived());
                existing.setLabels(parsed.labels());
                emails.save(existing);
                counts[1]++;
                return;
            }

            AppUser user = users.findById(userId).orElseThrow();
            EmailMessage entity = new EmailMessage(
                    user,
                    parsed.sender(),
                    parsed.recipient(),
                    parsed.subject(),
                    parsed.body(),
                    parsed.receivedAt());
            entity.setGmailMessageId(parsed.gmailMessageId());
            entity.setGmailThreadId(parsed.gmailThreadId());
            entity.setBodyHtml(parsed.bodyHtml());
            entity.setSnippet(parsed.snippet());
            entity.setLabels(parsed.labels());
            entity.setRead(parsed.read());
            entity.setStarred(parsed.starred());
            entity.setArchived(parsed.archived());
            entity.setHasAttachments(!parsed.attachments().isEmpty());

            EmailMessage saved = emails.save(entity);
            for (GmailMessageParser.ParsedAttachment att : parsed.attachments()) {
                attachments.save(new EmailAttachment(
                        saved, att.gmailAttachmentId(), att.filename(), att.mimeType(), att.sizeBytes()));
            }
            counts[0]++;
        });
    }

    private void ensureWatchIfConfigured(String accessToken, GmailSyncState state) {
        if (!props.isPubsubConfigured()) return;
        Instant renewCutoff = Instant.now().plus(24, ChronoUnit.HOURS);
        if (state.getWatchExpiration() != null && state.getWatchExpiration().isAfter(renewCutoff)) {
            return;
        }
        try {
            WatchResponse watch = gmail.watch(accessToken, props.getPubsubTopic());
            if (watch.getExpiration() != null) {
                state.setWatchExpiration(Instant.ofEpochMilli(watch.getExpiration()));
            }
            if (state.getHistoryId() == null && watch.getHistoryId() != null) {
                state.setHistoryId(watch.getHistoryId().toString());
            }
        } catch (Exception ex) {
            log.warn("Gmail watch registration skipped/failed (fallback sync remains active): {}", ex.getMessage());
        }
    }

    private GmailSyncState getOrCreateState(Long userId) {
        return syncStates.findByUserId(userId).orElseGet(() -> {
            AppUser user = users.findById(userId).orElseThrow();
            return syncStates.save(new GmailSyncState(user));
        });
    }

    private void markStatus(Long userId, SyncStatus status, String error) {
        tx.executeWithoutResult(t -> {
            GmailSyncState state = getOrCreateState(userId);
            state.setSyncStatus(status);
            state.setLastError(error);
            syncStates.save(state);
        });
    }

    private boolean hasMorePages(Long userId) {
        return syncStates.findByUserId(userId)
                .map(s -> s.getNextPageToken() != null && !s.getNextPageToken().isBlank())
                .orElse(false);
    }
}
