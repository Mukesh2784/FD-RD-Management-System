package com.ltm.training.fixedandrecurring;

import com.bank.fd.auth.entity.PasswordResetToken;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.repository.PasswordResetTokenRepository;
import com.bank.fd.auth.repository.RefreshTokenRepository;
import com.bank.fd.auth.repository.UserRepository;
import com.bank.fd.auth.service.PasswordResetService;
import com.bank.fd.auth.util.SecureTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordResetServiceTests {
    private PasswordResetTokenRepository tokens;
    private RefreshTokenRepository refreshTokens;
    private UserRepository users;
    private PasswordEncoder encoder;
    private PasswordResetService service;
    private User user;
    private PasswordResetToken token;

    @BeforeEach
    void setUp() {
        tokens = mock(PasswordResetTokenRepository.class);
        refreshTokens = mock(RefreshTokenRepository.class);
        users = mock(UserRepository.class);
        encoder = mock(PasswordEncoder.class);
        service = new PasswordResetService(tokens, refreshTokens, users, encoder);
        user = new User();
        user.setId(1L);
        user.setEnabled(true);
        user.setPassword("old-hash");
        token = new PasswordResetToken();
        token.setUser(user);
        token.setExpiresAt(Instant.now().plusSeconds(60));
        when(tokens.findUserIdByHash(SecureTokens.hash("token"))).thenReturn(Optional.of(1L));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(tokens.findByHashForUpdate(SecureTokens.hash("token"))).thenReturn(Optional.of(token));
    }

    @Test
    void successfulResetRevokesSessionsAndConsumesResetTokens() {
        when(encoder.encode("NewPassword1!")).thenReturn("new-hash");
        assertEquals(PasswordResetService.ResetResult.SUCCESS, service.reset("token", "NewPassword1!"));
        assertEquals("new-hash", user.getPassword());
        verify(tokens).consumeForUser(1L);
        verify(refreshTokens).revokeForUser(1L);
    }

    @Test
    void expiredOrUsedTokenIsRejected() {
        token.setExpiresAt(Instant.now().minusSeconds(1));
        assertEquals(PasswordResetService.ResetResult.INVALID_TOKEN, service.reset("token", "NewPassword1!"));
        token.setExpiresAt(Instant.now().plusSeconds(60));
        token.setUsed(true);
        assertEquals(PasswordResetService.ResetResult.INVALID_TOKEN, service.reset("token", "NewPassword1!"));
        verify(refreshTokens, never()).revokeForUser(anyLong());
    }

    @Test
    void rejectsWeakOverlongAndReusedPasswords() {
        assertFalse(PasswordResetService.isStrongPassword("short"));
        assertFalse(PasswordResetService.isStrongPassword("A1!" + "a".repeat(70)));
        assertEquals(PasswordResetService.ResetResult.WEAK_PASSWORD, service.reset("token", "weak"));
        when(encoder.matches("NewPassword1!", "old-hash")).thenReturn(true);
        assertEquals(PasswordResetService.ResetResult.PASSWORD_REUSED, service.reset("token", "NewPassword1!"));
    }
}
