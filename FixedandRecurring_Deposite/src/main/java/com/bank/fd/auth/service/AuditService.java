package com.bank.fd.auth.service;

import com.bank.fd.auth.entity.AuthenticationAudit;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.repository.AuthenticationAuditRepository;
import com.bank.fd.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Service
public class AuditService {
    private final AuthenticationAuditRepository audits;
    private final UserRepository users;

    public AuditService(AuthenticationAuditRepository audits, UserRepository users) {
        this.audits = audits;
        this.users = users;
    }

    @Transactional
    public void record(Long userId, String event, String status, String ip) {
        AuthenticationAudit audit = new AuthenticationAudit();
        User user = userId == null ? null : users.getReferenceById(userId);
        audit.setUser(user);
        audit.setEventType(event);
        audit.setStatus(status);
        audit.setIpAddress(ip);
        audit.setCreatedAt(Instant.now());
        audits.save(audit);
    }
}
