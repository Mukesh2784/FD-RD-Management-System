package com.ltm.training.fixedandrecurring;

import com.bank.fd.auth.entity.RefreshToken;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.repository.RefreshTokenRepository;
import com.bank.fd.auth.repository.UserRepository;
import com.bank.fd.auth.service.RefreshTokenService;
import com.bank.fd.auth.util.SecureTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RefreshTokenServiceTests {
    private RefreshTokenRepository tokens;
    private UserRepository users;
    private RefreshTokenService service;
    private User user;
    private RefreshToken existing;
    private final String raw = "test-refresh-token";

    @BeforeEach
    void setUp() {
        tokens = mock(RefreshTokenRepository.class);
        users = mock(UserRepository.class);
        service = new RefreshTokenService(tokens, users, 7);
        user = new User();
        user.setId(1L);
        user.setEnabled(true);
        user.setAccountNonLocked(true);
        existing = new RefreshToken();
        existing.setUser(user);
        existing.setTokenHash(SecureTokens.hash(raw));
        existing.setTokenFamilyId("family");
        existing.setExpiresAt(Instant.now().plusSeconds(60));
        when(tokens.findUserIdByHash(SecureTokens.hash(raw))).thenReturn(Optional.of(1L));
        when(tokens.findByHashForUpdate(SecureTokens.hash(raw))).thenReturn(Optional.of(existing));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
    }

    @Test
    void rotationStoresOnlyHashAndRevokesPreviousToken() {
        var result = service.rotate(raw).orElseThrow();
        assertTrue(existing.isRevoked());
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens).save(saved.capture());
        assertEquals(SecureTokens.hash(result.value()), saved.getValue().getTokenHash());
        assertEquals("family", saved.getValue().getTokenFamilyId());
        assertFalse(result.toString().contains(result.value()));
    }

    @Test
    void reuseRevokesFamily() {
        existing.setRevoked(true);
        assertTrue(service.rotate(raw).isEmpty());
        verify(tokens).revokeFamily("family");
        verify(tokens, never()).save(any());
    }

    @Test
    void expiredTokenIsNotRotated() {
        existing.setExpiresAt(Instant.now().minusSeconds(1));
        assertTrue(service.rotate(raw).isEmpty());
        assertTrue(existing.isRevoked());
        verify(tokens, never()).save(any());
    }

    @Test
    void logoutCannotRevokeAnotherUsersSession() {
        assertFalse(service.revoke(raw, 2L));
        verify(tokens, never()).revokeFamily(anyString());
    }
}
