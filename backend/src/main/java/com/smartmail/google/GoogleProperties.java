package com.smartmail.google;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GoogleProperties {
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final String pubsubTopic;
    private final String pubsubVerificationToken;
    private final String frontendUrl;
    private final int syncMaxResults;

    public GoogleProperties(
            @Value("${app.google.client-id:}") String clientId,
            @Value("${app.google.client-secret:}") String clientSecret,
            @Value("${app.google.redirect-uri:http://localhost:8080/api/auth/google/callback}") String redirectUri,
            @Value("${app.google.pubsub-topic:}") String pubsubTopic,
            @Value("${app.google.pubsub-verification-token:}") String pubsubVerificationToken,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl,
            @Value("${app.google.sync-max-results:50}") int syncMaxResults) {
        this.clientId = clientId == null ? "" : clientId.trim();
        this.clientSecret = clientSecret == null ? "" : clientSecret.trim();
        this.redirectUri = redirectUri == null ? "" : redirectUri.trim();
        this.pubsubTopic = pubsubTopic == null ? "" : pubsubTopic.trim();
        this.pubsubVerificationToken = pubsubVerificationToken == null ? "" : pubsubVerificationToken.trim();
        this.frontendUrl = frontendUrl == null ? "http://localhost:5173" : frontendUrl.trim();
        this.syncMaxResults = Math.max(10, Math.min(syncMaxResults, 200));
    }

    public String getClientId() { return clientId; }
    public String getClientSecret() { return clientSecret; }
    public String getRedirectUri() { return redirectUri; }
    public String getPubsubTopic() { return pubsubTopic; }
    public String getPubsubVerificationToken() { return pubsubVerificationToken; }
    public String getFrontendUrl() { return frontendUrl; }
    public int getSyncMaxResults() { return syncMaxResults; }
    public boolean isOAuthConfigured() { return !clientId.isBlank() && !clientSecret.isBlank() && !redirectUri.isBlank(); }
    public boolean isPubsubConfigured() { return !pubsubTopic.isBlank(); }
}
