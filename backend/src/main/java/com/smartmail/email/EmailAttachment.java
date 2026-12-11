package com.smartmail.email;

import jakarta.persistence.*;

@Entity
@Table(name = "email_attachments")
public class EmailAttachment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "email_id", nullable = false)
    private EmailMessage email;

    @Column(name = "gmail_attachment_id", nullable = false, length = 255)
    private String gmailAttachmentId;

    @Column(nullable = false, length = 255)
    private String filename;

    @Column(name = "mime_type", nullable = false, length = 190)
    private String mimeType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    protected EmailAttachment() {}

    public EmailAttachment(EmailMessage email, String gmailAttachmentId, String filename, String mimeType, long sizeBytes) {
        this.email = email;
        this.gmailAttachmentId = gmailAttachmentId;
        this.filename = filename;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
    }

    public Long getId() { return id; }
    public EmailMessage getEmail() { return email; }
    public String getGmailAttachmentId() { return gmailAttachmentId; }
    public String getFilename() { return filename; }
    public String getMimeType() { return mimeType; }
    public long getSizeBytes() { return sizeBytes; }
}
