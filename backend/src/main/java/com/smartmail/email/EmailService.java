package com.smartmail.email;

import com.smartmail.google.GmailApiClient;
import com.smartmail.google.GoogleOAuthService;
import com.smartmail.user.UserRepository;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EmailService {
    private final EmailRepository emails;
    private final EmailAttachmentRepository attachments;
    private final UserRepository users;
    private final GoogleOAuthService oauth;
    private final GmailApiClient gmail;

    public EmailService(
            EmailRepository emails,
            EmailAttachmentRepository attachments,
            UserRepository users,
            GoogleOAuthService oauth,
            GmailApiClient gmail) {
        this.emails = emails;
        this.attachments = attachments;
        this.users = users;
        this.oauth = oauth;
        this.gmail = gmail;
    }

    public EmailDtos.PagedEmailsResponse list(
            String userEmail,
            String query,
            String categoryParam,
            String readParam,
            String starredParam,
            String box,
            int page,
            int size) {
        Long userId = userId(userEmail);
        String q = (query == null || query.isBlank()) ? null : query.trim();

        EmailCategory category = null;
        if (categoryParam != null && !categoryParam.isBlank()) {
            try {
                category = EmailCategory.valueOf(categoryParam.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported category");
            }
        }

        Boolean read = parseOptionalBoolean(readParam);
        Boolean starred = parseOptionalBoolean(starredParam);
        Boolean archived = null;
        if ("inbox".equalsIgnoreCase(box)) {
            archived = Boolean.FALSE;
        } else if ("starred".equalsIgnoreCase(box)) {
            starred = Boolean.TRUE;
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));

        Page<EmailMessage> result = emails.search(
                userId,
                q,
                category,
                read,
                starred,
                archived,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "receivedAt")));

        List<EmailDtos.EmailResponse> items = result.getContent().stream()
                .map(EmailDtos.EmailResponse::from)
                .toList();

        return new EmailDtos.PagedEmailsResponse(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    @Transactional
    public EmailDtos.EmailResponse create(String email, EmailDtos.EmailRequest request) {
        var user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return EmailDtos.EmailResponse.from(emails.save(new EmailMessage(
                user, request.sender(), request.recipient(), request.subject(), request.body(), request.receivedAt())));
    }

    @Transactional
    public EmailDtos.EmailResponse update(String email, Long id, EmailDtos.EmailRequest request) {
        var entity = owned(email, id);
        entity.update(request.sender(), request.recipient(), request.subject(), request.body(), request.receivedAt());
        return withAttachments(entity);
    }

    public EmailDtos.EmailResponse get(String email, Long id) {
        return withAttachments(owned(email, id));
    }

    @Transactional
    public void delete(String email, Long id) {
        var entity = owned(email, id);
        if (entity.getGmailMessageId() != null) {
            Long uid = entity.getUser().getId();
            requireScope(uid, GoogleOAuthService.SCOPE_GMAIL_MODIFY, "delete emails in Gmail");
            gmail.trashMessage(oauth.getValidAccessToken(uid), entity.getGmailMessageId());
        }
        emails.delete(entity);
    }

    @Transactional
    public EmailDtos.EmailResponse setRead(String email, Long id, boolean value) {
        var entity = owned(email, id);
        if (entity.getGmailMessageId() != null) {
            Long uid = entity.getUser().getId();
            requireScope(uid, GoogleOAuthService.SCOPE_GMAIL_MODIFY, "update read state in Gmail");
            List<String> add = value ? List.of() : List.of("UNREAD");
            List<String> remove = value ? List.of("UNREAD") : List.of();
            gmail.modifyLabels(oauth.getValidAccessToken(uid), entity.getGmailMessageId(), add, remove);
            updateLabels(entity, add, remove);
        }
        entity.setRead(value);
        return withAttachments(emails.save(entity));
    }

    @Transactional
    public EmailDtos.EmailResponse setStarred(String email, Long id, boolean value) {
        var entity = owned(email, id);
        if (entity.getGmailMessageId() != null) {
            Long uid = entity.getUser().getId();
            requireScope(uid, GoogleOAuthService.SCOPE_GMAIL_MODIFY, "star emails in Gmail");
            List<String> add = value ? List.of("STARRED") : List.of();
            List<String> remove = value ? List.of() : List.of("STARRED");
            gmail.modifyLabels(oauth.getValidAccessToken(uid), entity.getGmailMessageId(), add, remove);
            updateLabels(entity, add, remove);
        }
        entity.setStarred(value);
        return withAttachments(emails.save(entity));
    }

    @Transactional
    public EmailDtos.EmailResponse setArchived(String email, Long id, boolean value) {
        var entity = owned(email, id);
        if (entity.getGmailMessageId() != null) {
            Long uid = entity.getUser().getId();
            requireScope(uid, GoogleOAuthService.SCOPE_GMAIL_MODIFY, "archive emails in Gmail");
            List<String> add = value ? List.of() : List.of("INBOX");
            List<String> remove = value ? List.of("INBOX") : List.of();
            gmail.modifyLabels(oauth.getValidAccessToken(uid), entity.getGmailMessageId(), add, remove);
            updateLabels(entity, add, remove);
        }
        entity.setArchived(value);
        return withAttachments(emails.save(entity));
    }

    public Map<String, Object> sendReply(String email, Long id, EmailDtos.SendReplyRequest request) {
        var entity = owned(email, id);
        Long uid = entity.getUser().getId();
        requireScope(uid, GoogleOAuthService.SCOPE_GMAIL_SEND, "send replies via Gmail");
        String accessToken = oauth.getValidAccessToken(uid);
        String recipient = extractReplyAddress(entity.getSender());
        var sent = gmail.sendReply(
                accessToken,
                recipient,
                request.subject(),
                request.body(),
                entity.getGmailThreadId(),
                null);
        return Map.of("sent", true, "gmailMessageId", sent.getId() != null ? sent.getId() : "");
    }

    public EmailMessage owned(String email, Long id) {
        return emails.findByIdAndUserId(id, userId(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Email not found"));
    }

    public Long userId(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"))
                .getId();
    }

    private EmailDtos.EmailResponse withAttachments(EmailMessage entity) {
        List<EmailDtos.AttachmentDto> attDtos = entity.isHasAttachments()
                ? attachments.findByEmailId(entity.getId()).stream().map(EmailDtos.AttachmentDto::from).toList()
                : List.of();
        return EmailDtos.EmailResponse.from(entity, attDtos);
    }

    private void requireScope(Long userId, String scope, String actionDescription) {
        if (!oauth.hasScope(userId, scope)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "INSUFFICIENT_GMAIL_SCOPE: Please grant Gmail action permissions to " + actionDescription + ".");
        }
    }

    private static void updateLabels(EmailMessage entity, List<String> add, List<String> remove) {
        Set<String> set = new LinkedHashSet<>();
        if (entity.getLabels() != null && !entity.getLabels().isBlank()) {
            for (String l : entity.getLabels().split(",")) {
                if (!l.isBlank()) set.add(l.trim());
            }
        }
        set.addAll(add);
        set.removeAll(remove);
        entity.setLabels(String.join(",", set));
    }

    private static String extractReplyAddress(String rawSender) {
        if (rawSender == null) return "";
        int lt = rawSender.indexOf('<');
        int gt = rawSender.indexOf('>');
        if (lt >= 0 && gt > lt) {
            return rawSender.substring(lt + 1, gt).trim();
        }
        return rawSender.trim();
    }

    private static Boolean parseOptionalBoolean(String raw) {
        if (raw == null || raw.isBlank()) return null;
        if ("true".equalsIgnoreCase(raw.trim())) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(raw.trim())) return Boolean.FALSE;
        return null;
    }
}
