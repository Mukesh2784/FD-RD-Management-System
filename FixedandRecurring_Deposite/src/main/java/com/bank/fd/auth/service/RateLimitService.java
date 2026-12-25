package com.bank.fd.auth.service;

import com.bank.fd.auth.util.SecureTokens;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

@Service
public class RateLimitService {
    private final JdbcTemplate jdbc;

    public RateLimitService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean allow(String scope, String identifier, int limit, Duration window) {
        Instant now = Instant.now();
        Timestamp start = Timestamp.from(now);
        Timestamp cutoff = Timestamp.from(now.minus(window));
        String key = SecureTokens.hash(scope + ":" + identifier);
        jdbc.update("""
                INSERT INTO authentication_rate_limits (bucket_key, window_start, attempts)
                VALUES (?, ?, 1)
                ON DUPLICATE KEY UPDATE
                    attempts = CASE WHEN window_start <= ? THEN 1 ELSE attempts + 1 END,
                    window_start = CASE WHEN window_start <= ? THEN ? ELSE window_start END
                """, key, start, cutoff, cutoff, start);
        Integer attempts = jdbc.queryForObject(
                "SELECT attempts FROM authentication_rate_limits WHERE bucket_key = ?", Integer.class, key);
        return attempts != null && attempts <= limit;
    }

    @Scheduled(fixedDelayString = "${auth.rate-limit-cleanup-ms:3600000}",
            initialDelayString = "${auth.rate-limit-cleanup-ms:3600000}")
    public void cleanupExpiredWindows() {
        jdbc.update("DELETE FROM authentication_rate_limits WHERE window_start < ?",
                Timestamp.from(Instant.now().minus(Duration.ofHours(2))));
    }
}
