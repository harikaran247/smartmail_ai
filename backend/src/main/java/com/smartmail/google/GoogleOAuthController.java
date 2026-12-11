package com.smartmail.google;

import com.smartmail.auth.AuthDtos;
import com.smartmail.email.EmailService;
import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class GoogleOAuthController {
    private final GoogleOAuthService oauth;
    private final EmailService emails;

    public GoogleOAuthController(GoogleOAuthService oauth, EmailService emails) {
        this.oauth = oauth;
        this.emails = emails;
    }

    @GetMapping("/auth/google/url")
    public GoogleDtos.AuthUrlResponse loginUrl() {
        return new GoogleDtos.AuthUrlResponse(oauth.createAuthorizationUrl(OAuthMode.LOGIN, null, false));
    }

    @GetMapping("/auth/google/callback")
    public void callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletResponse response) throws IOException {
        String redirectTarget = oauth.handleCallback(code, state, error);
        response.sendRedirect(redirectTarget);
    }

    @PostMapping("/auth/google/exchange")
    public AuthDtos.AuthResponse exchange(@RequestBody GoogleDtos.ExchangeRequest request) {
        return oauth.exchangeLoginCode(request.code());
    }

    @GetMapping("/gmail/connect/url")
    public GoogleDtos.AuthUrlResponse connectUrl(
            Principal principal,
            @RequestParam(defaultValue = "false") boolean includeActions) {
        Long userId = emails.userId(principal.getName());
        OAuthMode mode = includeActions ? OAuthMode.UPGRADE : OAuthMode.CONNECT;
        return new GoogleDtos.AuthUrlResponse(oauth.createAuthorizationUrl(mode, userId, includeActions));
    }

    @GetMapping("/gmail/status")
    public GoogleDtos.GmailStatusResponse status(Principal principal) {
        return oauth.status(emails.userId(principal.getName()));
    }

    @PostMapping("/gmail/disconnect")
    public Map<String, Boolean> disconnect(Principal principal) {
        oauth.disconnect(emails.userId(principal.getName()));
        return Map.of("connected", false);
    }
}
