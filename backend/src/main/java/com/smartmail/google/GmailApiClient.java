package com.smartmail.google;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.*;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class GmailApiClient {
    private static final String APPLICATION_NAME = "SmartMail AI";

    public static class HistoryExpiredException extends RuntimeException {
        public HistoryExpiredException(String message) { super(message); }
    }

    public static class GmailQuotaException extends RuntimeException {
        public GmailQuotaException(String message) { super(message); }
    }

    private Gmail client(String accessToken) throws GeneralSecurityException, IOException {
        GoogleCredentials credentials = GoogleCredentials.create(new AccessToken(accessToken, null));
        return new Gmail.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                GsonFactory.getDefaultInstance(),
                new HttpCredentialsAdapter(credentials))
                .setApplicationName(APPLICATION_NAME)
                .build();
    }

    public Profile getProfile(String accessToken) {
        try {
            return client(accessToken).users().getProfile("me").execute();
        } catch (IOException | GeneralSecurityException ex) {
            throw translate("Failed to read Gmail profile", ex);
        }
    }

    public ListMessagesResponse listMessages(String accessToken, String pageToken, int maxResults) {
        try {
            var req = client(accessToken).users().messages().list("me")
                    .setMaxResults((long) maxResults)
                    .setIncludeSpamTrash(false);
            if (pageToken != null && !pageToken.isBlank()) {
                req.setPageToken(pageToken);
            }
            return req.execute();
        } catch (IOException | GeneralSecurityException ex) {
            throw translate("Failed to list Gmail messages", ex);
        }
    }

    public Optional<Message> getMessage(String accessToken, String messageId) {
        try {
            Message msg = client(accessToken).users().messages().get("me", messageId).setFormat("full").execute();
            return Optional.ofNullable(msg);
        } catch (GoogleJsonResponseException ex) {
            if (ex.getStatusCode() == 404) {
                return Optional.empty();
            }
            throw translate("Failed to fetch Gmail message " + messageId, ex);
        } catch (IOException | GeneralSecurityException ex) {
            throw translate("Failed to fetch Gmail message " + messageId, ex);
        }
    }

    public ListHistoryResponse listHistory(String accessToken, String startHistoryId, String pageToken) {
        try {
            var req = client(accessToken).users().history().list("me")
                    .setStartHistoryId(new BigInteger(startHistoryId))
                    .setMaxResults(100L);
            if (pageToken != null && !pageToken.isBlank()) {
                req.setPageToken(pageToken);
            }
            return req.execute();
        } catch (GoogleJsonResponseException ex) {
            if (ex.getStatusCode() == 404) {
                throw new HistoryExpiredException("Gmail history ID expired");
            }
            throw translate("Failed to read Gmail history", ex);
        } catch (IOException | GeneralSecurityException ex) {
            throw translate("Failed to read Gmail history", ex);
        }
    }

    public WatchResponse watch(String accessToken, String topicName) {
        try {
            WatchRequest req = new WatchRequest()
                    .setTopicName(topicName)
                    .setLabelIds(List.of("INBOX"));
            return client(accessToken).users().watch("me", req).execute();
        } catch (IOException | GeneralSecurityException ex) {
            throw translate("Failed to register Gmail watch", ex);
        }
    }

    public void stopWatch(String accessToken) {
        try {
            client(accessToken).users().stop("me").execute();
        } catch (Exception ignored) {
            // Best-effort cleanup on disconnect
        }
    }

    public Message modifyLabels(String accessToken, String messageId, List<String> addLabels, List<String> removeLabels) {
        try {
            ModifyMessageRequest req = new ModifyMessageRequest();
            if (addLabels != null && !addLabels.isEmpty()) req.setAddLabelIds(addLabels);
            if (removeLabels != null && !removeLabels.isEmpty()) req.setRemoveLabelIds(removeLabels);
            return client(accessToken).users().messages().modify("me", messageId, req).execute();
        } catch (IOException | GeneralSecurityException ex) {
            throw translate("Failed to update Gmail message labels", ex);
        }
    }

    public void trashMessage(String accessToken, String messageId) {
        try {
            client(accessToken).users().messages().trash("me", messageId).execute();
        } catch (GoogleJsonResponseException ex) {
            if (ex.getStatusCode() == 404) return;
            throw translate("Failed to move Gmail message to trash", ex);
        } catch (IOException | GeneralSecurityException ex) {
            throw translate("Failed to move Gmail message to trash", ex);
        }
    }

    public Message sendReply(String accessToken, String to, String subject, String bodyText, String threadId, String inReplyTo) {
        try {
            Session session = Session.getInstance(new Properties());
            MimeMessage mime = new MimeMessage(session);
            mime.setRecipients(jakarta.mail.Message.RecipientType.TO, InternetAddress.parse(to));
            mime.setSubject(subject, "UTF-8");
            if (inReplyTo != null && !inReplyTo.isBlank()) {
                mime.setHeader("In-Reply-To", inReplyTo);
                mime.setHeader("References", inReplyTo);
            }
            mime.setText(bodyText, "UTF-8");

            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            mime.writeTo(buffer);
            String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(buffer.toByteArray());

            Message gmailMsg = new Message().setRaw(raw);
            if (threadId != null && !threadId.isBlank()) {
                gmailMsg.setThreadId(threadId);
            }
            return client(accessToken).users().messages().send("me", gmailMsg).execute();
        } catch (MessagingException | IOException | GeneralSecurityException ex) {
            throw translate("Failed to send reply via Gmail", ex);
        }
    }

    private RuntimeException translate(String context, Exception ex) {
        if (ex instanceof GoogleJsonResponseException gjre) {
            int code = gjre.getStatusCode();
            String msg = gjre.getDetails() != null && gjre.getDetails().getMessage() != null
                    ? gjre.getDetails().getMessage() : gjre.getMessage();
            if (code == 401) {
                return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Gmail authorization expired. Please reconnect Gmail.");
            }
            if (code == 403 && msg != null && (msg.toLowerCase().contains("insufficient") || msg.toLowerCase().contains("scope"))) {
                return new ResponseStatusException(HttpStatus.FORBIDDEN, "Insufficient Gmail permissions. Please grant Gmail action access.");
            }
            if (code == 429 || (code == 403 && msg != null && msg.toLowerCase().contains("rate"))) {
                return new GmailQuotaException("Gmail API rate limit reached: " + msg);
            }
            return new ResponseStatusException(HttpStatus.BAD_GATEWAY, context + ": " + msg);
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, context);
    }
}
