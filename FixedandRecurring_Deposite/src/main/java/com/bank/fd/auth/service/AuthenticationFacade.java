package com.bank.fd.auth.service;

import com.bank.fd.auth.dto.AuthDtos.TokenResponse;
import com.bank.fd.auth.dto.AuthDtos.UserProfile;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.exception.ApiException;
import com.bank.fd.auth.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationFacade {
    private final AuthService auth;
    private final RefreshTokenService refresh;
    private final UserRepository users;
    private final JwtService jwt;

    public AuthenticationFacade(AuthService auth, RefreshTokenService refresh, UserRepository users, JwtService jwt) {
        this.auth = auth;
        this.refresh = refresh;
        this.users = users;
        this.jwt = jwt;
    }

    @Transactional
    public LoginResult login(String email, String password, String ip) {
        var id = auth.authenticate(email, password, ip);
        if (id.isEmpty()) {
            return null;
        }
        var issued = refresh.issue(id.get());
        return new LoginResult(issued.value(), issued.expiresAt(), tokenResponse(id.get()));
    }

    @Transactional(readOnly = true)
    public TokenResponse tokenResponse(Long id) {
        User user = users.findById(id).filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        return new TokenResponse(jwt.createAccessToken(user), "Bearer", JwtService.EXPIRATION_SECONDS, profile(user));
    }

    @Transactional(readOnly = true)
    public UserProfile profile(Long id) {
        User user = users.findById(id).filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required"));
        return profile(user);
    }

    private UserProfile profile(User user) {
        return new UserProfile(user.getId(), user.getFullName(), user.getEmail(),
                user.getRoles().stream().map(role -> role.getRoleName()).sorted().toList());
    }

    public record LoginResult(String refreshToken, java.time.Instant expiresAt, TokenResponse response) {
        @Override public String toString() { return "LoginResult[expiresAt=" + expiresAt + "]"; }
    }
}
