package com.smartmail.email;

import com.smartmail.user.AppUser;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "emails", indexes = {
    @Index(name = "idx_emails_user_received", columnList = "user_id, received_at"),
    @Index(name = "idx_emails_user_archived", columnList = "user_id, is_archived, received_at")
})
public class EmailMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false, length = 190)
    private String sender;

    @Column(nullable = false, length = 190)
    private String recipient;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "body_html", columnDefinition = "MEDIUMTEXT")
    private String bodyHtml;

    @Column(length = 500)
    private String snippet;

    @Column(name = "gmail_message_id", length = 128)
    private String gmailMessageId;

    @Column(name = "gmail_thread_id", length = 128)
    private String gmailThreadId;

    @Column(length = 500)
    private String labels;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "is_starred", nullable = false)
    private boolean starred;

    @Column(name = "is_archived", nullable = false)
    private boolean archived;

    @Column(name = "has_attachments", nullable = false)
    private boolean hasAttachments;

    @Enumerated(EnumType.STRING) @Column(length = 30)
    private EmailCategory category;

    @Enumerated(EnumType.STRING) @Column(length = 20)
    private EmailPriority priority;

    @Column(name = "priority_reason", length = 500)
    private String priorityReason;

    @Column(name = "ai_classified_at")
    private Instant aiClassifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected EmailMessage() {}

    public EmailMessage(AppUser user, String sender, String recipient, String subject, String body, Instant receivedAt) {
        this.user = user;
        this.sender = sender;
        this.recipient = recipient;
        this.subject = subject;
        this.body = body;
        this.receivedAt = receivedAt == null ? Instant.now() : receivedAt;
    }

    @PreUpdate void touch() { updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }
    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public String getBodyHtml() { return bodyHtml; }
    public void setBodyHtml(String bodyHtml) { this.bodyHtml = bodyHtml; }
    public String getSnippet() { return snippet; }
    public void setSnippet(String snippet) { this.snippet = snippet; }
    public String getGmailMessageId() { return gmailMessageId; }
    public void setGmailMessageId(String gmailMessageId) { this.gmailMessageId = gmailMessageId; }
    public String getGmailThreadId() { return gmailThreadId; }
    public void setGmailThreadId(String gmailThreadId) { this.gmailThreadId = gmailThreadId; }
    public String getLabels() { return labels; }
    public void setLabels(String labels) { this.labels = labels; }
    public Instant getReceivedAt() { return receivedAt; }
    public void setReceivedAt(Instant receivedAt) { this.receivedAt = receivedAt; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public boolean isStarred() { return starred; }
    public void setStarred(boolean starred) { this.starred = starred; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public boolean isHasAttachments() { return hasAttachments; }
    public void setHasAttachments(boolean hasAttachments) { this.hasAttachments = hasAttachments; }
    public EmailCategory getCategory() { return category; }
    public void setCategory(EmailCategory category) { this.category = category; }
    public EmailPriority getPriority() { return priority; }
    public String getPriorityReason() { return priorityReason; }
    public Instant getAiClassifiedAt() { return aiClassifiedAt; }
    public void setAiClassifiedAt(Instant aiClassifiedAt) { this.aiClassifiedAt = aiClassifiedAt; }

    public void update(String sender, String recipient, String subject, String body, Instant receivedAt) {
        this.sender = sender;
        this.recipient = recipient;
        this.subject = subject;
        this.body = body;
        this.receivedAt = receivedAt == null ? this.receivedAt : receivedAt;
    }

    public void setPriority(EmailPriority priority, String reason) {
        this.priority = priority;
        this.priorityReason = reason;
    }
}
