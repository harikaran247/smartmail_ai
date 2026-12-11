package com.smartmail.google;

import com.smartmail.auth.AuthDtos;
import com.smartmail.security.JwtService;
import com.smartmail.security.TokenEncryptionService;
import com.smartmail.user.AppUser;
import com.smartmail.user.AuthProvider;
import com.smartmail.user.Role;
import com.smartmail.user.UserRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GoogleOAuthService {
    private static final Logger log = LoggerFactory.getLogger(GoogleOAuthService.class);

    public static final String SCOPE_OPENID = "openid";
    public static final String SCOPE_EMAIL = "email";
    public static final String SCOPE_PROFILE = "profile";
    public static final String SCOPE_GMAIL_READONLY = "https://www.googleapis.com/auth/gmail.readonly";
    public static final String SCOPE_GMAIL_MODIFY = "https://www.googleapis.com/auth/gmail.modify";
    public static final String SCOPE_GMAIL_SEND = "https://www.googleapis.com/auth/gmail.send";

    private static final String GOOGLE_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";
    private static final String GOOGLE_REVOKE_URL = "https://oauth2.googleapis.com/revoke";

    private final GoogleProperties props;
    private final TokenEncryptionService encryption;
    private final OAuthStateRepository states;
    private final OAuthExchangeCodeRepository exchangeCodes;
    private final GoogleAccountRepository googleAccounts;
    private final GmailSyncStateRepository syncStates;
    private final UserRepository users;
    private final JwtService jwtService;
    private final ApplicationEventPublisher events;
    private final RestClient http;
    private final SecureRandom random = new SecureRandom();

    public GoogleOAuthService(
            GoogleProperties props,
            TokenEncryptionService encryption,
            OAuthStateRepository states,
            OAuthExchangeCodeRepository exchangeCodes,
            GoogleAccountRepository googleAccounts,
            GmailSyncStateRepository syncStates,
            UserRepository users,
            JwtService jwtService,
            ApplicationEventPublisher events) {
        this.props = props;
        this.encryption = encryption;
        this.states = states;
        this.exchangeCodes = exchangeCodes;
        this.googleAccounts = googleAccounts;
        this.syncStates = syncStates;
        this.users = users;
        this.jwtService = jwtService;
        this.events = events;
        this.http = RestClient.create();
    }

    @Transactional
    public String createAuthorizationUrl(OAuthMode mode, Long userId, boolean includeActions) {
        requireConfigured();
        states.deleteByExpiresAtBefore(Instant.now());

        String state = randomToken(32);
        String verifier = randomToken(48);
        String challenge = pkceChallenge(verifier);
        String scopeString = buildScopeString(includeActions);

        states.save(new OAuthState(state, userId, mode, verifier, scopeString, Instant.now().plusSeconds(600)));

        StringBuilder url = new StringBuilder(GOOGLE_AUTH_URL)
                .append("?client_id=").append(encode(props.getClientId()))
                .append("&redirect_uri=").append(encode(props.getRedirectUri()))
                .append("&response_type=code")
                .append("&scope=").append(encode(scopeString))
                .append("&state=").append(encode(state))
                .append("&code_challenge=").append(encode(challenge))
                .append("&code_challenge_method=S256")
                .append("&access_type=offline")
                .append("&include_granted_scopes=true")
                .append("&prompt=").append(encode("select_account consent"));

        return url.toString();
    }

    @Transactional
    public String handleCallback(String code, String stateParam, String error) {
        if (error != null && !error.isBlank()) {
            return props.getFrontendUrl() + "/?oauth_error=" + encode(error);
        }
        if (code == null || code.isBlank() || stateParam == null || stateParam.isBlank()) {
            return props.getFrontendUrl() + "/?oauth_error=" + encode("Missing OAuth authorization code or state");
        }

        OAuthState oauthState = states.findById(stateParam).orElse(null);
        if (oauthState == null || oauthState.getExpiresAt().isBefore(Instant.now())) {
            if (oauthState != null) states.delete(oauthState);
            return props.getFrontendUrl() + "/?oauth_error=" + encode("OAuth session expired. Please try again.");
        }
        states.delete(oauthState);

        try {
            requireConfigured();
            Map<?, ?> tokenRes = exchangeCodeForTokens(code, oauthState.getCodeVerifier());
            String accessToken = stringVal(tokenRes.get("access_token"));
            String refreshToken = stringVal(tokenRes.get("refresh_token"));
            long expiresIn = numberVal(tokenRes.get("expires_in"), 3600L);
            String grantedScopes = stringVal(tokenRes.get("scope"));
            if (grantedScopes == null || grantedScopes.isBlank()) {
                grantedScopes = oauthState.getRequestedScopes();
            }
            if (accessToken == null) {
                return props.getFrontendUrl() + "/?oauth_error=" + encode("Google did not return an access token");
            }

            Map<?, ?> userInfo = fetchUserInfo(accessToken);
            String sub = stringVal(userInfo.get("sub"));
            String googleEmail = stringVal(userInfo.get("email"));
            String name = stringVal(userInfo.get("name"));
            boolean emailVerified = Boolean.TRUE.equals(userInfo.get("email_verified"));

            if (sub == null || googleEmail == null || !emailVerified) {
                return props.getFrontendUrl() + "/?oauth_error=" + encode("Verified Google email is required");
            }
            final String resolvedEmail = googleEmail.trim().toLowerCase();
            final String resolvedScopes = grantedScopes;

            AppUser user = resolveUser(oauthState, sub, resolvedEmail, name);
            if (!user.isEnabled()) {
                return props.getFrontendUrl() + "/?oauth_error=" + encode("This account is disabled");
            }

            GoogleAccount account = googleAccounts.findByUserId(user.getId())
                    .orElseGet(() -> new GoogleAccount(user, sub, resolvedEmail, resolvedScopes));

            account.setGoogleSub(sub);
            account.setGoogleEmail(resolvedEmail);
            account.setScopes(mergeScopes(account.getScopes(), resolvedScopes));
            account.setEncryptedAccessToken(encryption.encrypt(accessToken));
            account.setTokenExpiresAt(Instant.now().plusSeconds(Math.max(60, expiresIn - 30)));
            if (refreshToken != null && !refreshToken.isBlank()) {
                account.setEncryptedRefreshToken(encryption.encrypt(refreshToken));
            }
            googleAccounts.save(account);

            GmailSyncState syncState = syncStates.findByUserId(user.getId()).orElseGet(() -> new GmailSyncState(user));
            syncState.setLastError(null);
            syncStates.save(syncState);

            events.publishEvent(new GmailConnectedEvent(user.getId()));

            if (oauthState.getMode() == OAuthMode.LOGIN) {
                exchangeCodes.deleteByExpiresAtBefore(Instant.now());
                String exchangeCode = randomToken(32);
                exchangeCodes.save(new OAuthExchangeCode(exchangeCode, user.getId(), Instant.now().plusSeconds(120)));
                return props.getFrontendUrl() + "/?oauth_code=" + encode(exchangeCode);
            }
            return props.getFrontendUrl() + "/?gmail_connected=true";
        } catch (ResponseStatusException ex) {
            return props.getFrontendUrl() + "/?oauth_error=" + encode(ex.getReason() != null ? ex.getReason() : "Google authentication failed");
        } catch (Exception ex) {
            log.error("Google OAuth callback error", ex);
            return props.getFrontendUrl() + "/?oauth_error=" + encode("Google authentication failed");
        }
    }

    @Transactional
    public AuthDtos.AuthResponse exchangeLoginCode(String code) {
        if (code == null || code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OAuth exchange code is required");
        }
        OAuthExchangeCode record = exchangeCodes.findById(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired OAuth code"));
        exchangeCodes.delete(record);
        if (record.getExpiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "OAuth code expired");
        }
        AppUser user = users.findById(record.getUserId())
                .filter(AppUser::isEnabled)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found or disabled"));
        return new AuthDtos.AuthResponse(jwtService.create(user), user.getName(), user.getEmail(), user.getRole().name());
    }

    @Transactional
    public String getValidAccessToken(Long userId) {
        GoogleAccount account = googleAccounts.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Gmail is not connected"));

        if (account.getEncryptedAccessToken() != null && account.getTokenExpiresAt() != null
                && account.getTokenExpiresAt().isAfter(Instant.now().plusSeconds(60))) {
            return encryption.decrypt(account.getEncryptedAccessToken());
        }

        if (account.getEncryptedRefreshToken() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Gmail session expired. Please reconnect Gmail.");
        }

        String refreshToken = encryption.decrypt(account.getEncryptedRefreshToken());
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", props.getClientId());
        form.add("client_secret", props.getClientSecret());
        form.add("refresh_token", refreshToken);
        form.add("grant_type", "refresh_token");

        try {
            Map<?, ?> res = http.post()
                    .uri(GOOGLE_TOKEN_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            String newAccessToken = res == null ? null : stringVal(res.get("access_token"));
            if (newAccessToken == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Failed to refresh Gmail access token");
            }
            long expiresIn = numberVal(res.get("expires_in"), 3600L);
            account.setEncryptedAccessToken(encryption.encrypt(newAccessToken));
            account.setTokenExpiresAt(Instant.now().plusSeconds(Math.max(60, expiresIn - 30)));
            String newRefresh = stringVal(res.get("refresh_token"));
            if (newRefresh != null && !newRefresh.isBlank()) {
                account.setEncryptedRefreshToken(encryption.encrypt(newRefresh));
            }
            googleAccounts.save(account);
            return newAccessToken;
        } catch (RestClientException ex) {
            log.warn("Failed to refresh Google access token for user {}: {}", userId, ex.getMessage());
            syncStates.findByUserId(userId).ifPresent(state -> {
                state.setSyncStatus(SyncStatus.ERROR);
                state.setLastError("Google authorization expired or was revoked. Please reconnect Gmail.");
                syncStates.save(state);
            });
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Gmail authorization expired. Please reconnect Gmail.");
        }
    }

    @Transactional
    public void disconnect(Long userId) {
        googleAccounts.findByUserId(userId).ifPresent(account -> {
            String tokenToRevoke = account.getEncryptedRefreshToken() != null
                    ? encryption.decrypt(account.getEncryptedRefreshToken())
                    : (account.getEncryptedAccessToken() != null ? encryption.decrypt(account.getEncryptedAccessToken()) : null);
            if (tokenToRevoke != null) {
                try {
                    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
                    form.add("token", tokenToRevoke);
                    http.post().uri(GOOGLE_REVOKE_URL).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().toBodilessEntity();
                } catch (Exception ex) {
                    log.debug("Google token revocation skipped/failed: {}", ex.getMessage());
                }
            }
            googleAccounts.delete(account);
        });
        syncStates.deleteByUserId(userId);
    }

    public GoogleDtos.GmailStatusResponse status(Long userId) {
        var accountOpt = googleAccounts.findByUserId(userId);
        var syncOpt = syncStates.findByUserId(userId);
        if (accountOpt.isEmpty()) {
            return new GoogleDtos.GmailStatusResponse(
                    props.isOAuthConfigured() && encryption.isConfigured(),
                    props.isPubsubConfigured(),
                    false, null, false, false, "IDLE", null, null, null);
        }
        GoogleAccount acc = accountOpt.get();
        GmailSyncState sync = syncOpt.orElse(null);
        String scopes = acc.getScopes() == null ? "" : acc.getScopes();
        return new GoogleDtos.GmailStatusResponse(
                props.isOAuthConfigured() && encryption.isConfigured(),
                props.isPubsubConfigured(),
                true,
                acc.getGoogleEmail(),
                scopes.contains(SCOPE_GMAIL_MODIFY),
                scopes.contains(SCOPE_GMAIL_SEND),
                sync != null ? sync.getSyncStatus().name() : "IDLE",
                sync != null ? sync.getLastSyncedAt() : null,
                sync != null ? sync.getWatchExpiration() : null,
                sync != null ? sync.getLastError() : null);
    }

    public boolean hasScope(Long userId, String requiredScope) {
        return googleAccounts.findByUserId(userId)
                .map(a -> a.getScopes() != null && a.getScopes().contains(requiredScope))
                .orElse(false);
    }

    private AppUser resolveUser(OAuthState state, String sub, String googleEmail, String name) {
        var existingBySub = googleAccounts.findByGoogleSub(sub);
        if (state.getMode() == OAuthMode.CONNECT || state.getMode() == OAuthMode.UPGRADE) {
            if (state.getUserId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid linking session");
            }
            if (existingBySub.isPresent() && !existingBySub.get().getUser().getId().equals(state.getUserId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This Google account is already linked to another SmartMail user");
            }
            return users.findById(state.getUserId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        }

        if (existingBySub.isPresent()) {
            return existingBySub.get().getUser();
        }
        return users.findByEmail(googleEmail).orElseGet(() -> {
            String displayName = (name == null || name.isBlank()) ? googleEmail.split("@")[0] : name.trim();
            if (displayName.length() > 120) displayName = displayName.substring(0, 120);
            return users.save(new AppUser(displayName, googleEmail, Role.USER, AuthProvider.GOOGLE));
        });
    }

    private Map<?, ?> exchangeCodeForTokens(String code, String verifier) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", props.getClientId());
        form.add("client_secret", props.getClientSecret());
        form.add("redirect_uri", props.getRedirectUri());
        form.add("grant_type", "authorization_code");
        form.add("code_verifier", verifier);
        Map<?, ?> body = http.post()
                .uri(GOOGLE_TOKEN_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Empty token response from Google");
        return body;
    }

    private Map<?, ?> fetchUserInfo(String accessToken) {
        Map<?, ?> body = http.get()
                .uri(GOOGLE_USERINFO_URL)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(Map.class);
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to retrieve Google user profile");
        return body;
    }

    private void requireConfigured() {
        if (!props.isOAuthConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Google OAuth is not configured (set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET)");
        }
        if (!encryption.isConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "TOKEN_ENCRYPTION_KEY is not configured");
        }
    }

    private static String buildScopeString(boolean includeActions) {
        Set<String> scopes = new LinkedHashSet<>();
        scopes.add(SCOPE_OPENID);
        scopes.add(SCOPE_EMAIL);
        scopes.add(SCOPE_PROFILE);
        scopes.add(SCOPE_GMAIL_READONLY);
        if (includeActions) {
            scopes.add(SCOPE_GMAIL_MODIFY);
            scopes.add(SCOPE_GMAIL_SEND);
        }
        return String.join(" ", scopes);
    }

    private static String mergeScopes(String existing, String incoming) {
        Set<String> merged = new LinkedHashSet<>();
        if (existing != null) {
            for (String s : existing.split("\\s+")) if (!s.isBlank()) merged.add(s);
        }
        if (incoming != null) {
            for (String s : incoming.split("\\s+")) if (!s.isBlank()) merged.add(s);
        }
        return merged.stream().collect(Collectors.joining(" "));
    }

    private String randomToken(int byteLength) {
        byte[] bytes = new byte[byteLength];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String pkceChallenge(String verifier) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String stringVal(Object val) {
        return val == null ? null : val.toString();
    }

    private static long numberVal(Object val, long fallback) {
        if (val instanceof Number n) return n.longValue();
        try { return val != null ? Long.parseLong(val.toString()) : fallback; }
        catch (NumberFormatException ex) { return fallback; }
    }
}
