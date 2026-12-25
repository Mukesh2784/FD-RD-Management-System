package com.bank.fd.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AuthDtos {
    private AuthDtos() { }

    public record RegisterRequest(@NotBlank @Size(max = 100) String fullName,
                                  @NotBlank @Email @Size(max = 150) String email,
                                  @NotBlank @Size(max = 72) String password,
                                  @Size(max = 9) List<@NotBlank @Size(max = 50) String> roles) {
        @Override public String toString() { return "RegisterRequest[redacted]"; }
    }

    public record LoginRequest(@NotBlank @Email @Size(max = 150) String email,
                               @NotBlank @Size(max = 256) String password) {
        @Override public String toString() { return "LoginRequest[redacted]"; }
    }
    public record ForgotPasswordRequest(@NotBlank @Email @Size(max = 150) String email) { }
    public record ResetPasswordRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String challengeId,
                                       @NotBlank @Pattern(regexp = "[0-9]{6}") String otp,
                                       @NotBlank @Size(max = 72) String newPassword) {
        @Override public String toString() { return "ResetPasswordRequest[redacted]"; }
    }
    public record UserProfile(Long id, String fullName, String email, List<String> roles) { }
    public record TokenResponse(String accessToken, String tokenType, long expiresIn, UserProfile user) {
        @Override public String toString() { return "TokenResponse[tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]"; }
    }
    public record CsrfResponse(String headerName, String token) {
        @Override public String toString() { return "CsrfResponse[headerName=" + headerName + "]"; }
    }
}
