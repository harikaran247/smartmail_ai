package com.smartmail.google;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GmailSyncStateRepository extends JpaRepository<GmailSyncState, Long> {
    Optional<GmailSyncState> findByUserId(Long userId);
    List<GmailSyncState> findByWatchExpirationBefore(Instant cutoff);
    void deleteByUserId(Long userId);
}
