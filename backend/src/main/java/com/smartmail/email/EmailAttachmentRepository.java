package com.smartmail.email;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailAttachmentRepository extends JpaRepository<EmailAttachment, Long> {
    List<EmailAttachment> findByEmailId(Long emailId);
    void deleteByEmailId(Long emailId);
}
