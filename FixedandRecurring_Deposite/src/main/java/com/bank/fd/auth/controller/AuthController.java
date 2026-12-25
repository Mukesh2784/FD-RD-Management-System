package com.bank.fd.auth.controller;

import com.bank.fd.auth.dto.ApiResponse;
import com.bank.fd.auth.dto.AuthDtos.*;
import com.bank.fd.auth.exception.ApiException;
import com.bank.fd.auth.repository.UserRepository;
import com.bank.fd.auth.service.*;
import com.nimbusds.jose.jwk.JWKSet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final String COOKIE = "refresh_token";
    private final AuthenticationFacade authentication;
    private final RegistrationService registration;
    private final RefreshTokenService refresh;
    private final PasswordResetService reset;
    private final RateLimitService limits;
    private final UserRepository users;
    private final AuditService audit;
    private final JWKSet verificationKeys;
    @Value("${auth.local-otp.enabled:false}")
    private boolean localOtpEnabled;
    @Value("${auth.local-registration-roles.enabled:false}")
    private boolean localRegistrationRolesEnabled;

    public AuthController(AuthenticationFacade authentication, RegistrationService registration,
                          RefreshTokenService refresh, PasswordResetService reset,
                          RateLimitService limits, UserRepository users, AuditService audit,
                          JWKSet verificationKeys) {
        this.authentication = authentication;
        this.registration = registration;
        this.refresh = refresh;
        this.reset = reset;
        this.limits = limits;
        this.users = users;
        this.audit = audit;
        this.verificationKeys = verificationKeys;
    }

    @GetMapping("/csrf")
    public ApiResponse<CsrfResponse> csrf(CsrfToken token) {
        return ApiResponse.success("CSRF token retrieved", new CsrfResponse(token.getHeaderName(), token.getToken()));
    }

    @GetMapping("/jwks")
    public Map<String, Object> jwks() {
        return verificationKeys.toPublicJWKSet().toJSONObject();
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserProfile> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest servlet) {
        checkLimit("register-ip", servlet.getRemoteAddr(), 10, Duration.ofHours(1));
        if (localRegistrationRolesEnabled && request.roles() != null) {
            requireLocalRoleRegistration(servlet);
        }
        try {
            return ApiResponse.success("Account created", registration.register(request, servlet.getRemoteAddr()));
        } catch (DataIntegrityViolationException ex) {
            if (users.findByEmail(RegistrationService.normalizeEmail(request.email())).isPresent()) {
                throw RegistrationService.duplicateEmail();
            }
            throw ex;
        }
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest servlet,
                                            HttpServletResponse response) {
        String ip = servlet.getRemoteAddr();
        checkLimit("login-ip", ip, 30, Duration.ofMinutes(15));
        var result = authentication.login(request.email(), request.password(), ip);
        if (result == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials");
        }
        setCookie(response, result.refreshToken(), Duration.between(Instant.now(), result.expiresAt()));
        return ApiResponse.success("Login successful", result.response());
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(@CookieValue(name = COOKIE, required = false) String cookie,
                                              HttpServletRequest servlet, HttpServletResponse response) {
        checkLimit("refresh-ip", servlet.getRemoteAddr(), 120, Duration.ofMinutes(15));
        var issued = refresh.rotate(cookie);
        if (issued.isEmpty()) {
            setCookie(response, "", Duration.ZERO);
            audit.record(null, "REFRESH", "FAILURE", servlet.getRemoteAddr());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_SESSION", "Invalid or expired session");
        }
        var token = issued.get();
        var payload = authentication.tokenResponse(token.userId());
        setCookie(response, token.value(), Duration.between(Instant.now(), token.expiresAt()));
        audit.record(token.userId(), "REFRESH", "SUCCESS", servlet.getRemoteAddr());
        return ApiResponse.success("Token refreshed", payload);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@AuthenticationPrincipal Jwt jwt,
                                    @CookieValue(name = COOKIE, required = false) String cookie,
                                    HttpServletRequest servlet, HttpServletResponse response) {
        Long id = userId(jwt);
        boolean revoked = refresh.revoke(cookie, id);
        setCookie(response, "", Duration.ZERO);
        audit.record(id, "LOGOUT", revoked ? "SUCCESS" : "FAILURE", servlet.getRemoteAddr());
        if (!revoked) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_SESSION", "Invalid or expired session");
        }
        return ApiResponse.success("Session revoked; existing access token remains valid until expiry", null);
    }

    @PostMapping("/forgot-password")
    public ApiResponse<PasswordResetService.LocalOtp> forgot(@Valid @RequestBody ForgotPasswordRequest request,
                                                             HttpServletRequest servlet, HttpServletResponse response) {
        requireLocalOtp(servlet);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        String address = request.email().trim().toLowerCase(Locale.ROOT);
        checkLimit("local-otp-request-ip", servlet.getRemoteAddr(), 20, Duration.ofMinutes(15));
        checkLimit("local-otp-request-email", address, 3, Duration.ofMinutes(15));
        var otp = users.findByEmail(address).filter(user -> user.isEnabled())
                .map(user -> reset.issueLocalOtp(user.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Test account not found"));
        audit.record(null, "LOCAL_OTP_REQUEST", "SUCCESS", servlet.getRemoteAddr());
        return ApiResponse.success("Local test OTP created", otp);
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> reset(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest servlet) {
        requireLocalOtp(servlet);
        checkLimit("local-otp-reset-ip", servlet.getRemoteAddr(), 20, Duration.ofMinutes(15));
        checkLimit("local-otp-reset-challenge", request.challengeId(), 5, Duration.ofMinutes(15));
        var result = reset.resetLocalOtp(request.challengeId(), request.otp(), request.newPassword());
        audit.record(null, "LOCAL_OTP_RESET", result == PasswordResetService.ResetResult.SUCCESS ? "SUCCESS" : "FAILURE",
                servlet.getRemoteAddr());
        if (result != PasswordResetService.ResetResult.SUCCESS) {
            String message = result == PasswordResetService.ResetResult.WEAK_PASSWORD
                    ? "Password does not meet the password policy" : "Invalid reset request";
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
        }
        return ApiResponse.success("Password reset successful", null);
    }

    private void requireLocalOtp(HttpServletRequest request) {
        if (!localOtpEnabled) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "RESET_DISABLED",
                    "Password reset is available only in local test mode");
        }
        if (request.getHeader("Forwarded") != null || request.getHeader("X-Forwarded-For") != null
                || request.getHeader("X-Real-IP") != null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Direct local access only");
        }
        try {
            if (!InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress()) {
                throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Local access only");
            }
        } catch (UnknownHostException ex) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Local access only");
        }
    }

    private void requireLocalRoleRegistration(HttpServletRequest request) {
        if (request.getHeader("Forwarded") != null || request.getHeader("X-Forwarded-For") != null
                || request.getHeader("X-Real-IP") != null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Direct local access only");
        }
        try {
            if (!InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress()) {
                throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Local access only");
            }
        } catch (UnknownHostException ex) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Local access only");
        }
    }

    @GetMapping("/me")
    public ApiResponse<UserProfile> me(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("User details retrieved", authentication.profile(userId(jwt)));
    }

    private void checkLimit(String scope, String id, int maximum, Duration window) {
        if (!limits.allow(scope, id, maximum, window)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many requests");
        }
    }

    private Long userId(Jwt jwt) {
        try {
            return Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required");
        }
    }

    private void setCookie(HttpServletResponse response, String value, Duration age) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE, value).httpOnly(true).secure(true).sameSite("Strict")
                .path("/api/v1/auth").maxAge(age.isNegative() ? Duration.ZERO : age).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
