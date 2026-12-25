package com.ltm.training.fixedandrecurring;

import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.repository.AuthenticationAuditRepository;
import com.bank.fd.auth.repository.UserRepository;
import com.bank.fd.auth.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTests {
    private AuthenticationManager manager;
    private UserRepository users;
    private AuthenticationAuditRepository audits;
    private AuthService service;
    private User user;

    @BeforeEach
    void setUp() {
        manager = mock(AuthenticationManager.class);
        users = mock(UserRepository.class);
        audits = mock(AuthenticationAuditRepository.class);
        service = new AuthService(manager, users, audits);
        user = new User();
        user.setId(1L);
    }

    @Test
    void loginNormalizesEmailAndResetsFailureCount() {
        when(users.findIdByEmail("person@example.com")).thenReturn(Optional.of(1L));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        user.setFailedLoginAttempts(3);
        assertEquals(Optional.of(1L), service.authenticate(" Person@Example.com ", "password", "127.0.0.1"));
        assertEquals(0, user.getFailedLoginAttempts());
        verify(audits).save(any());
    }

    @Test
    void repeatedFailuresLockKnownAccount() {
        when(users.findIdByEmail("person@example.com")).thenReturn(Optional.of(1L));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("bad credentials"));
        for (int i = 0; i < 5; i++) {
            assertTrue(service.authenticate("person@example.com", "wrong", "127.0.0.1").isEmpty());
        }
        assertEquals(5, user.getFailedLoginAttempts());
        assertTrue(user.getLockedUntil().isAfter(Instant.now()));
    }

    @Test
    void unknownDisabledAndLockedAccountsReturnTheSameResult() {
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("bad credentials"))
                .thenThrow(new DisabledException("disabled")).thenThrow(new LockedException("locked"));
        assertTrue(service.authenticate("unknown@example.com", "password", "127.0.0.1").isEmpty());
        assertTrue(service.authenticate("unknown@example.com", "password", "127.0.0.1").isEmpty());
        assertTrue(service.authenticate("unknown@example.com", "password", "127.0.0.1").isEmpty());
    }
}
