package com.smartmail.google;

import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartHeader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

@Component
public class GmailMessageParser {
    private static final int MAX_PLAIN_BODY_CHARS = 50000;

    public record ParsedAttachment(String gmailAttachmentId, String filename, String mimeType, long sizeBytes) {}

    public record ParsedMessage(
            String gmailMessageId,
            String gmailThreadId,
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
            String labels,
            List<ParsedAttachment> attachments) {}

    public ParsedMessage parse(Message msg) {
        MessagePart payload = msg.getPayload();
        String from = header(payload, "From");
        String to = header(payload, "To");
        String subject = header(payload, "Subject");

        StringBuilder plain = new StringBuilder();
        StringBuilder html = new StringBuilder();
        List<ParsedAttachment> attachments = new ArrayList<>();
        walkParts(payload, plain, html, attachments);

        String bodyHtml = html.isEmpty() ? null : html.toString();
        String bodyText = plain.toString().trim();
        if (bodyText.isEmpty() && bodyHtml != null) {
            bodyText = Jsoup.parse(bodyHtml).text().trim();
        }
        if (bodyText.isEmpty()) {
            bodyText = msg.getSnippet() != null ? msg.getSnippet() : "(Empty message)";
        }
        if (bodyText.length() > MAX_PLAIN_BODY_CHARS) {
            bodyText = bodyText.substring(0, MAX_PLAIN_BODY_CHARS);
        }

        List<String> labelIds = msg.getLabelIds() == null ? List.of() : msg.getLabelIds();
        boolean read = !labelIds.contains("UNREAD");
        boolean starred = labelIds.contains("STARRED");
        boolean archived = !labelIds.contains("INBOX");

        Instant receivedAt = msg.getInternalDate() != null
                ? Instant.ofEpochMilli(msg.getInternalDate())
                : Instant.now();

        return new ParsedMessage(
                msg.getId(),
                msg.getThreadId(),
                truncate(blankFallback(from, "unknown"), 190),
                truncate(blankFallback(to, "me"), 190),
                truncate(blankFallback(subject, "(No subject)"), 255),
                bodyText,
                bodyHtml,
                truncate(blankFallback(msg.getSnippet(), ""), 500),
                receivedAt,
                read,
                starred,
                archived,
                truncate(String.join(",", labelIds), 500),
                attachments);
    }

    private static void walkParts(MessagePart part, StringBuilder plain, StringBuilder html, List<ParsedAttachment> attachments) {
        if (part == null) return;

        String mime = part.getMimeType() == null ? "" : part.getMimeType().toLowerCase();
        String filename = part.getFilename();
        if (filename != null && !filename.isBlank() && part.getBody() != null && part.getBody().getAttachmentId() != null) {
            long size = part.getBody().getSize() != null ? part.getBody().getSize() : 0L;
            attachments.add(new ParsedAttachment(
                    part.getBody().getAttachmentId(),
                    truncate(filename, 255),
                    truncate(mime.isBlank() ? "application/octet-stream" : mime, 190),
                    size));
        } else if (part.getBody() != null && part.getBody().getData() != null) {
            String decoded = decodeBase64Url(part.getBody().getData());
            if ("text/plain".equals(mime)) {
                if (!plain.isEmpty()) plain.append('\n');
                plain.append(decoded);
            } else if ("text/html".equals(mime)) {
                if (!html.isEmpty()) html.append('\n');
                html.append(decoded);
            }
        }

        if (part.getParts() != null) {
            for (MessagePart child : part.getParts()) {
                walkParts(child, plain, html, attachments);
            }
        }
    }

    private static String header(MessagePart payload, String name) {
        if (payload == null || payload.getHeaders() == null) return null;
        for (MessagePartHeader h : payload.getHeaders()) {
            if (name.equalsIgnoreCase(h.getName())) {
                return h.getValue();
            }
        }
        return null;
    }

    private static String decodeBase64Url(String data) {
        byte[] bytes = Base64.getUrlDecoder().decode(data);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static String blankFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}
