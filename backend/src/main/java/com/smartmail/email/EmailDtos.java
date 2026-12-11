package com.smartmail.email;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

public final class EmailDtos {
    private EmailDtos() {}

    public record EmailRequest(
            @NotBlank @Email @Size(max = 190) String sender,
            @NotBlank @Email @Size(max = 190) String recipient,
            @NotBlank @Size(max = 255) String subject,
            @NotBlank @Size(max = 20000) String body,
            Instant receivedAt) {}

    public record AttachmentDto(Long id, String gmailAttachmentId, String filename, String mimeType, long sizeBytes) {
        public static AttachmentDto from(EmailAttachment a) {
            return new AttachmentDto(a.getId(), a.getGmailAttachmentId(), a.getFilename(), a.getMimeType(), a.getSizeBytes());
        }
    }

    public record EmailResponse(
            Long id,
            String sender,
            String recipient,
            String subject,
            String body,
            String bodyHtml,
            String snippet,
            Instant receivedAt,
            boolean read,
            boolean starred,
            boolean archived,
            boolean hasAttachments,
            EmailCategory category,
            EmailPriority priority,
            String priorityReason,
            String gmailMessageId,
            String gmailThreadId,
            List<String> labels,
            List<AttachmentDto> attachments) {

        public static EmailResponse from(EmailMessage e) {
            return from(e, List.of());
        }

        public static EmailResponse from(EmailMessage e, List<AttachmentDto> attachments) {
            List<String> labelList = e.getLabels() == null || e.getLabels().isBlank()
                    ? List.of()
                    : Arrays.stream(e.getLabels().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
            return new EmailResponse(
                    e.getId(),
                    e.getSender(),
                    e.getRecipient(),
                    e.getSubject(),
                    e.getBody(),
                    e.getBodyHtml(),
                    e.getSnippet(),
                    e.getReceivedAt(),
                    e.isRead(),
                    e.isStarred(),
                    e.isArchived(),
                    e.isHasAttachments(),
                    e.getCategory(),
                    e.getPriority(),
                    e.getPriorityReason(),
                    e.getGmailMessageId(),
                    e.getGmailThreadId(),
                    labelList,
                    attachments);
        }
    }

    public record PagedEmailsResponse(
            List<EmailResponse> items,
            int page,
            int size,
            long totalElements,
            int totalPages) {}

    public record ToggleRequest(boolean value) {}

    public record SendReplyRequest(
            @NotBlank @Size(max = 255) String subject,
            @NotBlank @Size(max = 20000) String body) {}
}
