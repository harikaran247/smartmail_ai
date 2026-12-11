package com.smartmail.email;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailRepository extends JpaRepository<EmailMessage, Long> {
    Optional<EmailMessage> findByIdAndUserId(Long id, Long userId);
    Optional<EmailMessage> findByUserIdAndGmailMessageId(Long userId, String gmailMessageId);
    List<EmailMessage> findTop50ByUserIdAndCategoryIsNullAndAiClassifiedAtIsNullOrderByReceivedAtDesc(Long userId);
    List<EmailMessage> findTop8ByUserIdOrderByReceivedAtDesc(Long userId);

    @Query("""
            SELECT e FROM EmailMessage e
            WHERE e.user.id = :userId
              AND (:q IS NULL OR LOWER(e.subject) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(e.sender) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(e.body) LIKE LOWER(CONCAT('%', :q, '%')))
              AND (:category IS NULL OR e.category = :category)
              AND (:read IS NULL OR e.read = :read)
              AND (:starred IS NULL OR e.starred = :starred)
              AND (:archived IS NULL OR e.archived = :archived)
            """)
    Page<EmailMessage> search(
            @Param("userId") Long userId,
            @Param("q") String q,
            @Param("category") EmailCategory category,
            @Param("read") Boolean read,
            @Param("starred") Boolean starred,
            @Param("archived") Boolean archived,
            Pageable pageable);

    long countByUserId(Long userId);
    long countByUserIdAndReadFalse(Long userId);
    long countByUserIdAndReadTrue(Long userId);
    long countByUserIdAndStarredTrue(Long userId);
    long countByUserIdAndCategory(Long userId, EmailCategory category);
}
