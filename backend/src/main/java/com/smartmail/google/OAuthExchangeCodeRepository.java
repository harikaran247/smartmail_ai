package com.smartmail.google;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthExchangeCodeRepository extends JpaRepository<OAuthExchangeCode, String> {
    void deleteByExpiresAtBefore(Instant now);
}
