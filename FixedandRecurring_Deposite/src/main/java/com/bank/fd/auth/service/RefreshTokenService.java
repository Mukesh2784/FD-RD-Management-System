package com.bank.fd.auth.service;

import com.bank.fd.auth.entity.RefreshToken;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.repository.RefreshTokenRepository;
import com.bank.fd.auth.repository.UserRepository;
import com.bank.fd.auth.util.SecureTokens;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class RefreshTokenService {
    private final RefreshTokenRepository tokens;
    private final UserRepository users;
    private final Duration lifetime;

    public RefreshTokenService(RefreshTokenRepository tokens, UserRepository users,
                               @Value("${auth.refresh-token-days:7}") long lifetimeDays) {
        if (lifetimeDays < 1 || lifetimeDays > 30) {
            throw new IllegalArgumentException("auth.refresh-token-days must be between 1 and 30");
        }
        this.tokens = tokens;
        this.users = users;
        this.lifetime = Duration.ofDays(lifetimeDays);
    }

    @Transactional
    public IssuedToken issue(Long userId) {
        User user = users.findByIdForUpdate(userId).orElseThrow();
        if (!isUsable(user)) {
            throw new IllegalStateException("Cannot create a session for an unavailable account");
        }
        return create(user, UUID.randomUUID().toString());
    }

    @Transactional
    public Optional<IssuedToken> rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 256) {
            return Optional.empty();
        }
        String hash = SecureTokens.hash(rawToken);
        Optional<Long> userId = tokens.findUserIdByHash(hash);
        if (userId.isEmpty()) {
            return Optional.empty();
        }
        Optional<User> lockedUser = users.findByIdForUpdate(userId.get());
        if (lockedUser.isEmpty()) {
            return Optional.empty();
        }
        RefreshToken token = tokens.findByHashForUpdate(hash).orElseThrow();
        if (token.isRevoked()) {
            tokens.revokeFamily(token.getTokenFamilyId());
            return Optional.empty();
        }
        if (!token.getExpiresAt().isAfter(Instant.now()) || !isUsable(lockedUser.get())) {
            token.setRevoked(true);
            return Optional.empty();
        }
        token.setRevoked(true);
        return Optional.of(create(lockedUser.get(), token.getTokenFamilyId()));
    }

    @Transactional
    public boolean revoke(String rawToken, Long authenticatedUserId) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 256) {
            return false;
        }
        String hash = SecureTokens.hash(rawToken);
        Optional<Long> userId = tokens.findUserIdByHash(hash);
        if (userId.isEmpty() || !userId.get().equals(authenticatedUserId)) {
            return false;
        }
        if (users.findByIdForUpdate(authenticatedUserId).isEmpty()) {
            return false;
        }
        RefreshToken token = tokens.findByHashForUpdate(hash).orElseThrow();
        if (token.isRevoked() || !token.getExpiresAt().isAfter(Instant.now())) {
            return false;
        }
        tokens.revokeFamily(token.getTokenFamilyId());
        return true;
    }

    private IssuedToken create(User user, String family) {
        String raw = SecureTokens.generate();
        Instant now = Instant.now();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(SecureTokens.hash(raw));
        token.setTokenFamilyId(family);
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(lifetime));
        tokens.save(token);
        return new IssuedToken(raw, user.getId(), token.getExpiresAt());
    }

    private boolean isUsable(User user) {
        return user.isEnabled() && user.isAccountNonLocked()
                && (user.getLockedUntil() == null || !user.getLockedUntil().isAfter(Instant.now()));
    }

    public record IssuedToken(String value, Long userId, Instant expiresAt) {
        @Override
        public String toString() {
            return "IssuedToken[userId=" + userId + ", expiresAt=" + expiresAt + "]";
        }
    }
}
