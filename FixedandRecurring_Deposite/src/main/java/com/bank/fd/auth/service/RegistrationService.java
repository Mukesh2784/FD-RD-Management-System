package com.bank.fd.auth.service;

import com.bank.fd.auth.dto.AuthDtos.RegisterRequest;
import com.bank.fd.auth.dto.AuthDtos.UserProfile;
import com.bank.fd.auth.entity.Role;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.exception.ApiException;
import com.bank.fd.auth.repository.RoleRepository;
import com.bank.fd.auth.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class RegistrationService {
    private static final String CUSTOMER_ROLE = "ROLE_CUSTOMER";
    private static final Map<String, String> LOCAL_ROLE_SELECTIONS = Map.of(
            "ADMIN", "ROLE_ADMIN",
            "DEPOSIT_STAFF", "ROLE_DEPOSIT_STAFF",
            "DEPOSIT_CHECKER", "ROLE_DEPOSIT_CHECKER",
            "RATE_ADMIN", "ROLE_RATE_ADMIN",
            "PRODUCT_ADMIN", "ROLE_PRODUCT_ADMINISTRATOR",
            "PRODUCT_ADMINISTRATOR", "ROLE_PRODUCT_ADMINISTRATOR",
            "RATE_MAKER", "ROLE_RATE_MAKER",
            "RATE_CHECKER", "ROLE_RATE_CHECKER",
            "AUDITOR", "ROLE_AUDITOR",
            "CUSTOMER", CUSTOMER_ROLE);
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final boolean localRegistrationRolesEnabled;

    public RegistrationService(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder,
                               AuditService audit,
                               @org.springframework.beans.factory.annotation.Value(
                                       "${auth.local-registration-roles.enabled:false}")
                               boolean localRegistrationRolesEnabled) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.localRegistrationRolesEnabled = localRegistrationRolesEnabled;
    }

    @Transactional
    public UserProfile register(RegisterRequest request, String ipAddress) {
        if (!PasswordResetService.isStrongPassword(request.password())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST",
                    "Password does not meet the password policy");
        }
        String email = normalizeEmail(request.email());
        if (users.findByEmail(email).isPresent()) {
            throw duplicateEmail();
        }
        List<String> roleNames = selectedRoleNames(request.roles());
        List<Role> selectedRoles = roleNames.stream()
                .map(roleName -> roles.findByRoleName(roleName)
                        .orElseThrow(() -> new IllegalStateException("Role is not configured: " + roleName)))
                .toList();
        Instant now = Instant.now();
        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setEnabled(true);
        user.setAccountNonLocked(true);
        user.setFailedLoginAttempts(0);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.getRoles().addAll(selectedRoles);
        users.saveAndFlush(user);
        audit.record(user.getId(), "REGISTER", "SUCCESS", ipAddress);
        return new UserProfile(user.getId(), user.getFullName(), user.getEmail(), roleNames);
    }

    private List<String> selectedRoleNames(List<String> requestedRoles) {
        if (!localRegistrationRolesEnabled) {
            if (requestedRoles != null && requestedRoles.stream()
                    .anyMatch(role -> !"CUSTOMER".equals(normalizeRole(role)))) {
                throw new ApiException(HttpStatus.FORBIDDEN, "ROLE_SELECTION_DISABLED",
                        "Role selection is disabled; enable local registration roles for disposable local testing");
            }
            return List.of(CUSTOMER_ROLE);
        }
        if (requestedRoles == null || requestedRoles.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Select at least one role");
        }

        Set<String> selected = new LinkedHashSet<>();
        for (String requestedRole : requestedRoles) {
            String normalized = normalizeRole(requestedRole);
            String roleName = LOCAL_ROLE_SELECTIONS.get(normalized);
            if (roleName == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Selected role is not allowed");
            }
            selected.add(roleName);
        }
        return selected.stream().sorted().toList();
    }

    private static String normalizeRole(String role) {
        String normalized = role.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        return normalized.startsWith("ROLE_") ? normalized.substring("ROLE_".length()) : normalized;
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static ApiException duplicateEmail() {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Email is already registered");
    }
}
