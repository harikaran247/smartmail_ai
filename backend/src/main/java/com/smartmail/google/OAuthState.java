package com.smartmail.google;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "oauth_states")
public class OAuthState {
    @Id
    @Column(nullable = false, length = 128)
    private String state;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OAuthMode mode;

    @Column(name = "code_verifier", nullable = false, length = 128)
    private String codeVerifier;

    @Column(name = "requested_scopes", nullable = false, length = 1000)
    private String requestedScopes;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected OAuthState() {}

    public OAuthState(String state, Long userId, OAuthMode mode, String codeVerifier, String requestedScopes, Instant expiresAt) {
        this.state = state;
        this.userId = userId;
        this.mode = mode;
        this.codeVerifier = codeVerifier;
        this.requestedScopes = requestedScopes;
        this.expiresAt = expiresAt;
    }

    public String getState() { return state; }
    public Long getUserId() { return userId; }
    public OAuthMode getMode() { return mode; }
    public String getCodeVerifier() { return codeVerifier; }
    public String getRequestedScopes() { return requestedScopes; }
    public Instant getExpiresAt() { return expiresAt; }
}
