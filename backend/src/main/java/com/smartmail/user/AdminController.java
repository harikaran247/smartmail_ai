package com.smartmail.user;

import com.smartmail.email.EmailRepository;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final UserRepository users;
    private final EmailRepository emails;
    public AdminController(UserRepository users, EmailRepository emails) { this.users = users; this.emails = emails; }
    @GetMapping("/users") public List<Map<String,Object>> users() {
        return users.findAll().stream().map(u -> Map.<String,Object>of("id",u.getId(),"name",u.getName(),"email",u.getEmail(),
                "role",u.getRole().name(),"enabled",u.isEnabled(),"createdAt",u.getCreatedAt())).toList();
    }
    @GetMapping("/stats") public Map<String,Long> stats() { return Map.of("users",users.count(),"emails",emails.count()); }
    @PatchMapping("/users/{id}/enabled")
    @Transactional
    public Map<String,Object> enabled(@PathVariable Long id, @RequestBody Map<String,Boolean> body) {
        var user = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Boolean enabled = body.get("enabled");
        if (enabled == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "enabled is required");
        if (user.getRole() == Role.ADMIN && !enabled) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Administrator accounts cannot be disabled");
        }
        user.setEnabled(enabled);
        users.save(user);
        return Map.of("id", user.getId(), "enabled", user.isEnabled());
    }
}
