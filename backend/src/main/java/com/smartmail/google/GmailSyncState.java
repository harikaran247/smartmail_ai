package com.smartmail.google;

import com.smartmail.user.AppUser;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "gmail_sync_states")
public class GmailSyncState {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private AppUser user;

    @Column(name = "history_id", length = 64)
    private String historyId;

    @Column(name = "watch_expiration")
    private Instant watchExpiration;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "sync_status", nullable = false, length = 20)
    private SyncStatus syncStatus = SyncStatus.IDLE;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "next_page_token", length = 255)
    private String nextPageToken;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected GmailSyncState() {}

    public GmailSyncState(AppUser user) {
        this.user = user;
    }

    @PreUpdate
    void touch() { updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public String getHistoryId() { return historyId; }
    public void setHistoryId(String historyId) { this.historyId = historyId; }
    public Instant getWatchExpiration() { return watchExpiration; }
    public void setWatchExpiration(Instant watchExpiration) { this.watchExpiration = watchExpiration; }
    public Instant getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(Instant lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }
    public SyncStatus getSyncStatus() { return syncStatus; }
    public void setSyncStatus(SyncStatus syncStatus) { this.syncStatus = syncStatus; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public String getNextPageToken() { return nextPageToken; }
    public void setNextPageToken(String nextPageToken) { this.nextPageToken = nextPageToken; }
    public Instant getUpdatedAt() { return updatedAt; }
}
