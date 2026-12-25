package com.bank.fd.auth.repository;

import com.bank.fd.auth.entity.AuthenticationAudit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthenticationAuditRepository extends JpaRepository<AuthenticationAudit, Long> {
}
