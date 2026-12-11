package com.smartmail.google;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoogleAccountRepository extends JpaRepository<GoogleAccount, Long> {
    Optional<GoogleAccount> findByUserId(Long userId);
    Optional<GoogleAccount> findByGoogleSub(String googleSub);
    Optional<GoogleAccount> findByGoogleEmailIgnoreCase(String googleEmail);
    void deleteByUserId(Long userId);
}
