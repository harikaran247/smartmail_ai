package com.smartmail.email;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/emails")
public class EmailController {
    private final EmailService service;

    public EmailController(EmailService service) { this.service = service; }

    @GetMapping
    public EmailDtos.PagedEmailsResponse list(
            Principal p,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String read,
            @RequestParam(required = false) String starred,
            @RequestParam(required = false) String box,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return service.list(p.getName(), q, category, read, starred, box, page, size);
    }

    @PostMapping
    public EmailDtos.EmailResponse create(Principal p, @Valid @RequestBody EmailDtos.EmailRequest body) {
        return service.create(p.getName(), body);
    }

    @GetMapping("/{id}")
    public EmailDtos.EmailResponse get(Principal p, @PathVariable Long id) {
        return service.get(p.getName(), id);
    }

    @PutMapping("/{id}")
    public EmailDtos.EmailResponse update(Principal p, @PathVariable Long id, @Valid @RequestBody EmailDtos.EmailRequest body) {
        return service.update(p.getName(), id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Principal p, @PathVariable Long id) {
        service.delete(p.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/read")
    public EmailDtos.EmailResponse read(Principal p, @PathVariable Long id, @RequestBody EmailDtos.ToggleRequest body) {
        return service.setRead(p.getName(), id, body.value());
    }

    @PatchMapping("/{id}/star")
    public EmailDtos.EmailResponse star(Principal p, @PathVariable Long id, @RequestBody EmailDtos.ToggleRequest body) {
        return service.setStarred(p.getName(), id, body.value());
    }

    @PatchMapping("/{id}/archive")
    public EmailDtos.EmailResponse archive(Principal p, @PathVariable Long id, @RequestBody EmailDtos.ToggleRequest body) {
        return service.setArchived(p.getName(), id, body.value());
    }

    @PostMapping("/{id}/reply/send")
    public Map<String, Object> sendReply(Principal p, @PathVariable Long id, @Valid @RequestBody EmailDtos.SendReplyRequest body) {
        return service.sendReply(p.getName(), id, body);
    }
}
