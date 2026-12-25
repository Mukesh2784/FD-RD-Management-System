package com.bank.fd.auth.service;

import com.bank.fd.auth.entity.AuthenticationAudit;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.repository.AuthenticationAuditRepository;
import com.bank.fd.auth.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.AccountExpiredException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthService {
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final AuthenticationManager authenticationManager;
    private final UserRepository users;
    private final AuthenticationAuditRepository audits;

    public AuthService(AuthenticationManager authenticationManager, UserRepository users,
                       AuthenticationAuditRepository audits) {
        this.authenticationManager = authenticationManager;
        this.users = users;
        this.audits = audits;
    }

    @Transactional
    public Optional<Long> authenticate(String email, String password, String ipAddress) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        Optional<User> user = users.findIdByEmail(normalized).flatMap(users::findByIdForUpdate);
        boolean success;
        try {
            authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(normalized,
                            password.getBytes(StandardCharsets.UTF_8).length > 72 ? "" : password));
            success = password.getBytes(StandardCharsets.UTF_8).length <= 72;
            if (!success) {
                user.ifPresent(this::recordFailure);
            }
        } catch (BadCredentialsException ex) {
            user.ifPresent(this::recordFailure);
            success = false;
        } catch (DisabledException | LockedException | AccountExpiredException | CredentialsExpiredException ex) {
            success = false;
        }
        if (success && user.isEmpty()) {
            throw new IllegalStateException("Authenticated account could not be found");
        }
        if (success) {
            user.get().setFailedLoginAttempts(0);
            user.get().setLockedUntil(null);
            user.get().setUpdatedAt(Instant.now());
        }
        AuthenticationAudit audit = new AuthenticationAudit();
        audit.setUser(user.orElse(null));
        audit.setEventType("LOGIN");
        audit.setStatus(success ? "SUCCESS" : "FAILURE");
        audit.setIpAddress(ipAddress);
        audit.setCreatedAt(Instant.now());
        audits.save(audit);
        return success ? Optional.of(user.orElseThrow().getId()) : Optional.empty();
    }

    private void recordFailure(User user) {
        Instant now = Instant.now();
        int failures = user.getLockedUntil() != null && !user.getLockedUntil().isAfter(now)
                ? 1 : user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(failures);
        if (failures >= MAX_FAILED_ATTEMPTS) {
            user.setLockedUntil(now.plus(LOCK_DURATION));
        }
        user.setUpdatedAt(now);
    }
}
