package com.smartmail.google;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "oauth_exchange_codes")
public class OAuthExchangeCode {
    @Id
    @Column(nullable = false, length = 128)
    private String code;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected OAuthExchangeCode() {}

    public OAuthExchangeCode(String code, Long userId, Instant expiresAt) {
        this.code = code;
        this.userId = userId;
        this.expiresAt = expiresAt;
    }

    public String getCode() { return code; }
    public Long getUserId() { return userId; }
    public Instant getExpiresAt() { return expiresAt; }
}
