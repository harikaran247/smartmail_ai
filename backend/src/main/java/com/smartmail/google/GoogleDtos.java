package com.smartmail.google;

import java.time.Instant;

public final class GoogleDtos {
    private GoogleDtos() {}

    public record AuthUrlResponse(String url) {}
    public record ExchangeRequest(String code) {}
    public record GmailStatusResponse(
            boolean oauthConfigured,
            boolean pubsubConfigured,
            boolean connected,
            String googleEmail,
            boolean hasModifyScope,
            boolean hasSendScope,
            String syncStatus,
            Instant lastSyncedAt,
            Instant watchExpiration,
            String lastError) {}
}
