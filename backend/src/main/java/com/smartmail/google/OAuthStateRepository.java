package com.smartmail.google;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthStateRepository extends JpaRepository<OAuthState, String> {
    void deleteByExpiresAtBefore(Instant now);
}
