package com.smartmail.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.smartmail.security.JwtService;
import com.smartmail.user.AppUser;
import com.smartmail.user.Role;
import com.smartmail.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AuthServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JwtService jwt = mock(JwtService.class);

    @Test
    void regularRegistrationCreatesUserWithHashedPassword() {
        when(users.existsByEmail("alex@example.com")).thenReturn(false);
        when(encoder.encode("password-123")).thenReturn("bcrypt-hash");
        when(users.save(any(AppUser.class))).thenAnswer(call -> call.getArgument(0));
        when(jwt.create(any(AppUser.class))).thenReturn("signed-token");

        var result = service("", "").register(new AuthDtos.RegisterRequest("Alex", "alex@example.com", "password-123", null));

        assertEquals("USER", result.role());
        assertEquals("signed-token", result.token());
        verify(users).save(argThat(user -> user.getRole() == Role.USER && user.getPassword().equals("bcrypt-hash")));
    }

    @Test
    void configuredAdminMustPresentBootstrapKey() {
        when(users.existsByEmail("admin@example.com")).thenReturn(false);
        var service = service("admin@example.com", "a-private-key-that-is-at-least-32-chars");

        var error = assertThrows(ResponseStatusException.class, () -> service.register(
                new AuthDtos.RegisterRequest("Admin", "admin@example.com", "password-123", "wrong-key")));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(users, never()).save(any());
    }

    @Test
    void configuredAdminReceivesAdminRoleWithValidBootstrapKey() {
        when(users.existsByEmail("admin@example.com")).thenReturn(false);
        when(encoder.encode("password-123")).thenReturn("bcrypt-hash");
        when(users.save(any(AppUser.class))).thenAnswer(call -> call.getArgument(0));
        when(jwt.create(any(AppUser.class))).thenReturn("signed-token");

        var result = service("admin@example.com", "a-private-key-that-is-at-least-32-chars")
                .register(new AuthDtos.RegisterRequest("Admin", "admin@example.com", "password-123", "a-private-key-that-is-at-least-32-chars"));

        assertEquals("ADMIN", result.role());
    }

    private AuthService service(String adminEmail, String bootstrapKey) {
        return new AuthService(users, encoder, jwt, adminEmail, bootstrapKey);
    }
}
