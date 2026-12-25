package com.bank.fd.auth.service;

import com.bank.fd.auth.entity.PasswordResetToken;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.repository.PasswordResetTokenRepository;
import com.bank.fd.auth.repository.RefreshTokenRepository;
import com.bank.fd.auth.repository.UserRepository;
import com.bank.fd.auth.util.SecureTokens;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class PasswordResetService {
    private static final Pattern UPPER = Pattern.compile("[A-Z]");
    private static final Pattern LOWER = Pattern.compile("[a-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");
    private static final Pattern SPECIAL = Pattern.compile("[^A-Za-z0-9\\s]");

    private final PasswordResetTokenRepository tokens;
    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public PasswordResetService(PasswordResetTokenRepository tokens, RefreshTokenRepository refreshTokens,
                                UserRepository users, PasswordEncoder encoder) {
        this.tokens = tokens;
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional
    public ResetToken issue(Long userId) {
        return issueToken(userId, SecureTokens.generate());
    }

    @Transactional
    public LocalOtp issueLocalOtp(Long userId) {
        String challenge = SecureTokens.generate();
        String otp = SecureTokens.generateOtp();
        ResetToken token = issueToken(userId, challenge + "." + otp);
        return new LocalOtp(challenge, otp, token.expiresAt());
    }

    private ResetToken issueToken(Long userId, String raw) {
        User user = users.findByIdForUpdate(userId).orElseThrow();
        if (!user.isEnabled()) {
            throw new IllegalStateException("Cannot create a reset token for a disabled account");
        }
        tokens.consumeForUser(userId);
        Instant now = Instant.now();
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(SecureTokens.hash(raw));
        token.setCreatedAt(now);
        token.setExpiresAt(now.plusSeconds(900));
        tokens.save(token);
        return new ResetToken(raw, token.getExpiresAt());
    }

    @Transactional
    public ResetResult reset(String rawToken, String newPassword) {
        if (rawToken != null && rawToken.contains(".")) {
            return ResetResult.INVALID_TOKEN;
        }
        return resetToken(rawToken, newPassword);
    }

    @Transactional
    public ResetResult resetLocalOtp(String challengeId, String otp, String newPassword) {
        if (challengeId == null || !challengeId.matches("[A-Za-z0-9_-]{43}")
                || otp == null || !otp.matches("[0-9]{6}")) {
            return ResetResult.INVALID_TOKEN;
        }
        return resetToken(challengeId + "." + otp, newPassword);
    }

    private ResetResult resetToken(String rawToken, String newPassword) {
        if (!isStrongPassword(newPassword)) {
            return ResetResult.WEAK_PASSWORD;
        }
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 256) {
            return ResetResult.INVALID_TOKEN;
        }
        String hash = SecureTokens.hash(rawToken);
        Optional<Long> userId = tokens.findUserIdByHash(hash);
        if (userId.isEmpty()) {
            return ResetResult.INVALID_TOKEN;
        }
        Optional<User> user = users.findByIdForUpdate(userId.get());
        if (user.isEmpty()) {
            return ResetResult.INVALID_TOKEN;
        }
        PasswordResetToken token = tokens.findByHashForUpdate(hash).orElseThrow();
        if (token.isUsed() || !token.getExpiresAt().isAfter(Instant.now()) || !user.get().isEnabled()) {
            return ResetResult.INVALID_TOKEN;
        }
        if (encoder.matches(newPassword, user.get().getPassword())) {
            return ResetResult.PASSWORD_REUSED;
        }
        user.get().setPassword(encoder.encode(newPassword));
        user.get().setUpdatedAt(Instant.now());
        tokens.consumeForUser(userId.get());
        refreshTokens.revokeForUser(userId.get());
        return ResetResult.SUCCESS;
    }

    public static boolean isStrongPassword(String password) {
        return password != null && password.length() >= 8
                && password.getBytes(StandardCharsets.UTF_8).length <= 72
                && UPPER.matcher(password).find() && LOWER.matcher(password).find()
                && DIGIT.matcher(password).find() && SPECIAL.matcher(password).find();
    }

    public enum ResetResult {
        SUCCESS, INVALID_TOKEN, WEAK_PASSWORD, PASSWORD_REUSED
    }

    public record ResetToken(String value, Instant expiresAt) {
        @Override
        public String toString() {
            return "ResetToken[expiresAt=" + expiresAt + "]";
        }

    }

    public record LocalOtp(String challengeId, String otp, Instant expiresAt) {
        @Override
        public String toString() {
            return "LocalOtp[expiresAt=" + expiresAt + "]";
        }
    }
}
