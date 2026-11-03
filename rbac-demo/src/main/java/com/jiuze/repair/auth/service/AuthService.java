package com.jiuze.repair.auth.service;

import com.jiuze.repair.auth.api.*;
import com.jiuze.repair.auth.config.AuthProperties;
import com.jiuze.repair.auth.domain.AuthSession;
import com.jiuze.repair.auth.domain.LoginAttempt;
import com.jiuze.repair.auth.domain.RefreshToken;
import com.jiuze.repair.auth.repository.AuthSessionRepository;
import com.jiuze.repair.auth.repository.LoginAttemptRepository;
import com.jiuze.repair.auth.repository.RefreshTokenRepository;
import com.jiuze.repair.auth.security.CurrentUserPrincipal;
import com.jiuze.repair.identity.domain.AppUser;
import com.jiuze.repair.identity.repository.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final AuthSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final LoginAttemptRepository loginAttempts;
    private final PasswordEncoder passwords;
    private final PasswordPolicy passwordPolicy;
    private final CredentialHasher hasher;
    private final JwtTokenService jwtTokens;
    private final AuthUserViewFactory views;
    private final AuthProperties properties;
    private final String dummyPasswordHash;

    public AuthService(
            AppUserRepository users,
            AuthSessionRepository sessions,
            RefreshTokenRepository refreshTokens,
            LoginAttemptRepository loginAttempts,
            PasswordEncoder passwords,
            PasswordPolicy passwordPolicy,
            CredentialHasher hasher,
            JwtTokenService jwtTokens,
            AuthUserViewFactory views,
            AuthProperties properties) {
        this.users = users;
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
        this.loginAttempts = loginAttempts;
        this.passwords = passwords;
        this.passwordPolicy = passwordPolicy;
        this.hasher = hasher;
        this.jwtTokens = jwtTokens;
        this.views = views;
        this.properties = properties;
        this.dummyPasswordHash = passwords.encode("dummy-password-for-timing-only");
    }

    @Transactional(noRollbackFor = AuthException.class)
    public AuthResult login(LoginRequest request, String sourceAddress) {
        validateConfiguration();
        String username = normalizeUsername(request.username());
        String usernameHash = hasher.sha256(username);
        String sourceHash = hasher.sha256(sourceAddress == null ? "unknown" : sourceAddress);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime since = now.minus(properties.loginWindow());
        // check failures limitation
        if (loginAttempts.countByUsernameHashAndSuccessfulFalseAndAttemptedAtAfter(usernameHash, since)
            >= properties.maxLoginFailuresPerUser()
            || loginAttempts.countBySourceHashAndSuccessfulFalseAndAttemptedAtAfter(sourceHash, since)
               >= properties.maxLoginFailuresPerSource()) {
            throw new AuthException(HttpStatus.TOO_MANY_REQUESTS, "LOGIN_RATE_LIMITED", "登录尝试过多，请稍后重试");
        }

        Optional<AppUser> found = users.findByUsername(username);
        String storedHash = found.map(AppUser::getPasswordHash).orElse(dummyPasswordHash);
        boolean passwordMatches = safeMatches(request.password(), storedHash);
        AppUser user = found.orElse(null);
        boolean success = passwordMatches && user != null && user.isEnabled();
        // login attempts record
        loginAttempts.save(new LoginAttempt(usernameHash, sourceHash, success, now));
        loginAttempts.deleteByAttemptedAtBefore(now.minusDays(30));
        if (!success) throw AuthException.unauthorized();
        // session record
        AuthSession session = sessions.save(new AuthSession(user.getId(), now, now.plus(properties.sessionTtl())));
        String rawRefreshToken = hasher.newRefreshToken();
        refreshTokens.save(new RefreshToken(
                session.getId(),
                hasher.sha256(rawRefreshToken),
                now,
                session.getExpiresAt(),
                null));
        return result(user, session, rawRefreshToken, now);
    }

    @Transactional(noRollbackFor = AuthException.class)
    public AuthResult refresh(String rawRefreshToken) {
        validateConfiguration();
        if (rawRefreshToken == null || rawRefreshToken.isBlank())
            throw AuthException.invalidToken();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        RefreshToken current = refreshTokens
                .findByTokenHashForUpdate(hasher.sha256(rawRefreshToken))
                .orElseThrow(AuthException::invalidToken);
        // valid session
        AuthSession session = sessions.findByIdForUpdate(current.getSessionId())
                .orElseThrow(AuthException::invalidToken);

        if (!current.isUsableAt(now) || !session.isActiveAt(now)) {
            revokeSession(session, now, "TOKEN_REUSE_OR_EXPIRED");
            throw AuthException.invalidToken();
        }
        // valid user
        AppUser user = users.findById(session.getUserId()).orElseThrow(AuthException::invalidToken);
        if (!user.isEnabled()) {
            revokeSession(session, now, "USER_DISABLED");
            throw AuthException.invalidToken();
        }

        current.consume(now);
        String nextRawToken = hasher.newRefreshToken();
        refreshTokens.save(new RefreshToken(
                session.getId(),
                hasher.sha256(nextRawToken),
                now,
                session.getExpiresAt(),
                current.getId()));
        return result(user, session, nextRawToken, now);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;
        refreshTokens.findByTokenHashForUpdate(hasher.sha256(rawRefreshToken))
                .flatMap(token -> sessions.findByIdForUpdate(token.getSessionId()))
                .ifPresent(session ->
                        revokeSession(
                                session,
                                OffsetDateTime.now(ZoneOffset.UTC),
                                "LOGOUT"));
    }

    @Transactional(readOnly = true)
    public CurrentUserView me(CurrentUserPrincipal principal) {
        AppUser user = users.findById(principal.id())
                .filter(AppUser::isEnabled)
                .orElseThrow(AuthException::invalidToken);
        return views.create(user);
    }

    @Transactional
    public void changePassword(CurrentUserPrincipal principal, ChangePasswordRequest request) {
        passwordPolicy.validate(request.newPassword());
        AppUser user = users.findByIdForUpdate(principal.id())
                .filter(AppUser::isEnabled)
                .orElseThrow(AuthException::invalidToken);

        if (!safeMatches(request.currentPassword(), user.getPasswordHash())) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "CURRENT_PASSWORD_INVALID", "当前密码错误");
        }
        if (safeMatches(request.newPassword(), user.getPasswordHash())) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "PASSWORD_UNCHANGED", "新密码不能与当前密码相同");
        }

        user.changePasswordHash(passwords.encode(request.newPassword()), false);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        for (AuthSession session : sessions.findByUserIdAndRevokedAtIsNull(user.getId())) {
            session.revoke(now, "PASSWORD_CHANGED");
            refreshTokens.revokeBySessionId(session.getId(), now);
        }
    }

    private AuthResult result(AppUser user, AuthSession session, String rawRefreshToken, OffsetDateTime now) {
        String accessToken = jwtTokens.issue(user, session, now.toInstant());
        AuthResponse response = new AuthResponse(
                accessToken,
                "Bearer",
                properties.accessTokenTtl().toSeconds(),
                views.create(user));
        return new AuthResult(response, rawRefreshToken);
    }

    private void revokeSession(AuthSession session, OffsetDateTime now, String reason) {
        session.revoke(now, reason);
        refreshTokens.revokeBySessionId(session.getId(), now);
    }

    private boolean safeMatches(String raw, String encoded) {
        try {
            return passwords.matches(raw, encoded);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static String normalizeUsername(String username) {
        // Using Locale.ROOT avoids unexpected locale-dependent differences for ordinary case normalization.
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }

    private void validateConfiguration() {
        if (properties.accessTokenTtl() == null
            || properties.accessTokenTtl().isNegative() || properties.accessTokenTtl().isZero()
            || properties.sessionTtl() == null || properties.sessionTtl().compareTo(properties.accessTokenTtl()) <= 0
            || properties.loginWindow() == null || properties.loginWindow().isNegative() || properties.loginWindow().isZero()
            || properties.maxLoginFailuresPerUser() < 1
            || properties.maxLoginFailuresPerSource() < properties.maxLoginFailuresPerUser()) {
            throw new IllegalStateException("app.auth 时长或登录限流配置无效");
        }
    }
}
