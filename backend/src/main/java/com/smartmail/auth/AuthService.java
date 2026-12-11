package com.smartmail.auth;

import com.smartmail.security.JwtService;
import com.smartmail.user.AppUser;
import com.smartmail.user.Role;
import com.smartmail.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final String adminEmail;
    private final String adminBootstrapKey;
    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       @Value("${app.admin-email:}") String adminEmail,
                       @Value("${app.admin-bootstrap-key:}") String adminBootstrapKey) {
        this.users = users; this.encoder = encoder; this.jwt = jwt; this.adminEmail = adminEmail; this.adminBootstrapKey = adminBootstrapKey;
        if (!adminBootstrapKey.isBlank() && adminBootstrapKey.length() < 32)
            throw new IllegalArgumentException("ADMIN_BOOTSTRAP_KEY must be at least 32 characters");
    }
    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes");
        if (users.existsByEmail(email)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        Role role = Role.USER;
        if (!adminEmail.isBlank() && adminEmail.equalsIgnoreCase(email)) {
            if (adminBootstrapKey.isBlank() || request.adminBootstrapKey() == null
                    || !java.security.MessageDigest.isEqual(adminBootstrapKey.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                            request.adminBootstrapKey().getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator setup key is invalid");
            role = Role.ADMIN;
        }
        AppUser user = users.save(new AppUser(request.name().trim(), email, encoder.encode(request.password()), role));
        return response(user);
    }
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        AppUser user = users.findByEmail(request.email().trim().toLowerCase())
                .filter(AppUser::isEnabled)
                .filter(u -> u.getPassword() != null && encoder.matches(request.password(), u.getPassword()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return response(user);
    }
    private AuthDtos.AuthResponse response(AppUser user) { return new AuthDtos.AuthResponse(jwt.create(user), user.getName(), user.getEmail(), user.getRole().name()); }
}
