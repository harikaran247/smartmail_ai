package com.smartmail.google;

import static org.junit.jupiter.api.Assertions.*;

import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartBody;
import com.google.api.services.gmail.model.MessagePartHeader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class GmailMessageParserTest {
    private final GmailMessageParser parser = new GmailMessageParser();

    @Test
    void parsesMultipartMessageHeadersLabelsAndAttachments() {
        MessagePart plain = new MessagePart()
                .setMimeType("text/plain")
                .setBody(new MessagePartBody().setData(b64("Plain invoice body")));
        MessagePart html = new MessagePart()
                .setMimeType("text/html")
                .setBody(new MessagePartBody().setData(b64("<p>HTML invoice</p>")));
        MessagePart attachment = new MessagePart()
                .setFilename("invoice.pdf")
                .setMimeType("application/pdf")
                .setBody(new MessagePartBody().setAttachmentId("att-123").setSize(2048));

        MessagePart root = new MessagePart()
                .setMimeType("multipart/mixed")
                .setHeaders(List.of(
                        new MessagePartHeader().setName("From").setValue("billing@acme.com"),
                        new MessagePartHeader().setName("To").setValue("user@example.com"),
                        new MessagePartHeader().setName("Subject").setValue("Monthly Invoice")))
                .setParts(List.of(plain, html, attachment));

        Message msg = new Message()
                .setId("gmail-1")
                .setThreadId("thread-1")
                .setInternalDate(1700000000000L)
                .setLabelIds(List.of("INBOX", "UNREAD", "STARRED"))
                .setSnippet("Plain invoice...")
                .setPayload(root);

        var parsed = parser.parse(msg);

        assertEquals("gmail-1", parsed.gmailMessageId());
        assertEquals("thread-1", parsed.gmailThreadId());
        assertEquals("billing@acme.com", parsed.sender());
        assertEquals("Monthly Invoice", parsed.subject());
        assertEquals("Plain invoice body", parsed.body());
        assertEquals("<p>HTML invoice</p>", parsed.bodyHtml());
        assertFalse(parsed.read());
        assertTrue(parsed.starred());
        assertFalse(parsed.archived());
        assertEquals(1, parsed.attachments().size());
        assertEquals("invoice.pdf", parsed.attachments().getFirst().filename());
    }

    @Test
    void extractsPlainTextWhenOnlyHtmlPartExists() {
        MessagePart html = new MessagePart()
                .setMimeType("text/html")
                .setHeaders(List.of(
                        new MessagePartHeader().setName("From").setValue("news@site.com"),
                        new MessagePartHeader().setName("Subject").setValue("Digest")))
                .setBody(new MessagePartBody().setData(b64("<div><h1>Hello</h1><p>World</p></div>")));

        Message msg = new Message()
                .setId("gmail-2")
                .setLabelIds(List.of())
                .setPayload(html);

        var parsed = parser.parse(msg);
        assertEquals("Hello World", parsed.body());
        assertTrue(parsed.read());
        assertTrue(parsed.archived());
    }

    private static String b64(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
