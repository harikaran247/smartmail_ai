package com.smartmail.email;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.smartmail.google.GmailApiClient;
import com.smartmail.google.GoogleOAuthService;
import com.smartmail.user.AppUser;
import com.smartmail.user.Role;
import com.smartmail.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class EmailServiceTest {
    private final EmailRepository emails = mock(EmailRepository.class);
    private final EmailAttachmentRepository attachments = mock(EmailAttachmentRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final GoogleOAuthService oauth = mock(GoogleOAuthService.class);
    private final GmailApiClient gmail = mock(GmailApiClient.class);

    private final EmailService service = new EmailService(emails, attachments, users, oauth, gmail);

    @Test
    void archiveSyncsWithGmailWhenScopeGranted() {
        AppUser user = new AppUser("Alex", "alex@example.com", "hash", Role.USER);
        ReflectionTestUtils.setField(user, "id", 10L);
        EmailMessage msg = new EmailMessage(user, "a@b.com", "alex@example.com", "Hello", "Body", Instant.now());
        ReflectionTestUtils.setField(msg, "id", 42L);
        msg.setGmailMessageId("gm-1");
        msg.setLabels("INBOX,UNREAD");

        when(users.findByEmail("alex@example.com")).thenReturn(Optional.of(user));
        when(emails.findByIdAndUserId(42L, 10L)).thenReturn(Optional.of(msg));
        when(oauth.hasScope(10L, GoogleOAuthService.SCOPE_GMAIL_MODIFY)).thenReturn(true);
        when(oauth.getValidAccessToken(10L)).thenReturn("access-tok");
        when(emails.save(any(EmailMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = service.setArchived("alex@example.com", 42L, true);

        assertTrue(res.archived());
        assertFalse(res.labels().contains("INBOX"));
        verify(gmail).modifyLabels("access-tok", "gm-1", List.of(), List.of("INBOX"));
    }

    @Test
    void archiveRejectsWithoutGmailModifyScope() {
        AppUser user = new AppUser("Alex", "alex@example.com", "hash", Role.USER);
        ReflectionTestUtils.setField(user, "id", 10L);
        EmailMessage msg = new EmailMessage(user, "a@b.com", "alex@example.com", "Hello", "Body", Instant.now());
        ReflectionTestUtils.setField(msg, "id", 42L);
        msg.setGmailMessageId("gm-1");

        when(users.findByEmail("alex@example.com")).thenReturn(Optional.of(user));
        when(emails.findByIdAndUserId(42L, 10L)).thenReturn(Optional.of(msg));
        when(oauth.hasScope(10L, GoogleOAuthService.SCOPE_GMAIL_MODIFY)).thenReturn(false);

        var ex = assertThrows(ResponseStatusException.class, () -> service.setArchived("alex@example.com", 42L, true));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(gmail);
    }
}
