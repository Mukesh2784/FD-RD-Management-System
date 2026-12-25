package com.ltm.training.fixedandrecurring;

import com.bank.fd.auth.config.LocalOtpGuard;
import com.bank.fd.auth.util.SecureTokens;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.JWKSet;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.security.interfaces.RSAPublicKey;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "auth.local-otp.enabled=true",
        "auth.local-registration-roles.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:local_otp_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "eureka.client.enabled=false"
})
@ActiveProfiles("local-otp")
@AutoConfigureMockMvc
class LocalOtpTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @MockitoBean RSAPublicKey jwtPublicKey;
    @MockitoBean JWKSet verificationJwkSet;
    @MockitoBean JwtEncoder jwtEncoder;
    @MockitoBean JwtDecoder jwtDecoder;

    @BeforeEach
    void setup() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS authentication_rate_limits (bucket_key VARCHAR(64) PRIMARY KEY, window_start TIMESTAMP NOT NULL, attempts INT NOT NULL)");
        jdbc.update("DELETE FROM authentication_rate_limits");
        jdbc.update("DELETE FROM authentication_audit");
        jdbc.update("DELETE FROM password_reset_tokens");
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM roles");
        jdbc.update("DELETE FROM users");
        jdbc.update("INSERT INTO users (id, full_name, email, password, enabled, account_non_locked, failed_login_attempts, created_at, updated_at) VALUES (1, 'Local User', 'user@example.test', ?, TRUE, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", encoder.encode("OldPassword1!"));
        jdbc.execute("ALTER TABLE users ALTER COLUMN id RESTART WITH 2");
    }

    @Test
    void explicitLocalConfigurationAndGuard() {
        MockEnvironment valid = new MockEnvironment().withProperty("auth.local-otp.enabled", "true")
                .withProperty("server.address", "127.0.0.1");
        valid.setActiveProfiles("local-otp");
        assertDoesNotThrow(() -> new LocalOtpGuard(valid));
        valid.setActiveProfiles("local-otp", "production");
        assertThrows(IllegalStateException.class, () -> new LocalOtpGuard(valid));
        valid.setActiveProfiles("local-otp");
        valid.setProperty("server.address", "0.0.0.0");
        assertThrows(IllegalStateException.class, () -> new LocalOtpGuard(valid));
        valid.setProperty("server.address", "127.0.0.1");
        valid.setProperty("auth.local-otp.enabled", "false");
        assertThrows(IllegalStateException.class, () -> new LocalOtpGuard(valid));
        valid.setActiveProfiles("production");
        valid.setProperty("auth.local-otp.enabled", "true");
        assertThrows(IllegalStateException.class, () -> new LocalOtpGuard(valid));
    }

    @Test
    void registrationAndLoginReturnEverySelectedRoleFromTheUiPayload() throws Exception {
        jdbc.update("INSERT INTO roles (id, role_name) VALUES (1, 'ROLE_CUSTOMER'), "
                + "(2, 'ROLE_PRODUCT_ADMINISTRATOR'), (3, 'ROLE_RATE_MAKER'), (4, 'ROLE_RATE_CHECKER'), "
                + "(5, 'ROLE_ADMIN'), (6, 'ROLE_DEPOSIT_STAFF'), (7, 'ROLE_DEPOSIT_CHECKER'), "
                + "(8, 'ROLE_RATE_ADMIN'), (9, 'ROLE_AUDITOR')");
        String[] expectedRoles = {"ROLE_ADMIN", "ROLE_AUDITOR", "ROLE_CUSTOMER", "ROLE_DEPOSIT_CHECKER",
                "ROLE_DEPOSIT_STAFF", "ROLE_PRODUCT_ADMINISTRATOR", "ROLE_RATE_ADMIN",
                "ROLE_RATE_CHECKER", "ROLE_RATE_MAKER"};
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenAnswer(invocation -> {
            JwtEncoderParameters parameters = invocation.getArgument(0);
            assertEquals(java.util.List.of(expectedRoles), parameters.getClaims().getClaim("roles"));
            return Jwt.withTokenValue("local-test-access-token")
                    .header("alg", "RS256").claims(claims -> claims.putAll(parameters.getClaims().getClaims()))
                    .build();
        });
        var csrf = csrf();
        String body = """
                {"fullName":"Multi Role User","email":"multi@example.test","password":"ValidPassword1!",
                 "roles":["PRODUCT_ADMIN","RATE_MAKER","RATE_CHECKER","CUSTOMER","ROLE_ADMIN",
                          "DEPOSIT_STAFF","ROLE_DEPOSIT_CHECKER","RATE_ADMIN","AUDITOR"]}
                """;

        mvc.perform(post("/api/v1/auth/register").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.roles").value(org.hamcrest.Matchers.contains(expectedRoles)));
        assertEquals(9, jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_roles ur JOIN users u ON ur.user_id=u.id WHERE u.email=?",
                Integer.class, "multi@example.test"));

        MvcResult login = mvc.perform(post("/api/v1/auth/login").cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token()).contentType("application/json")
                        .content("{\"email\":\"multi@example.test\",\"password\":\"ValidPassword1!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.roles").value(org.hamcrest.Matchers.contains(expectedRoles)))
                .andReturn();
        mvc.perform(post("/api/v1/auth/refresh").cookie(csrf.cookie(),
                                login.getResponse().getCookie("refresh_token"))
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.roles").value(org.hamcrest.Matchers.contains(expectedRoles)));
    }

    @Test
    void localRegistrationRejectsInvalidOrIndirectRoleSelectionsWithoutSavingAccounts() throws Exception {
        var csrf = csrf();
        for (String selection : new String[]{"[]", "[\"ROLE_UNKNOWN\"]", "[\"\"]", "[null]",
                "[\"CUSTOMER\",\"CUSTOMER\",\"CUSTOMER\",\"CUSTOMER\",\"CUSTOMER\","
                        + "\"CUSTOMER\",\"CUSTOMER\",\"CUSTOMER\",\"CUSTOMER\",\"CUSTOMER\"]"}) {
            mvc.perform(post("/api/v1/auth/register").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                            .contentType("application/json").content("""
                                    {"fullName":"Test User","email":"invalid@example.test","password":"ValidPassword1!",
                                     "roles":%s}
                                    """.formatted(selection)))
                    .andExpect(status().isBadRequest());
        }
        String body = """
                {"fullName":"Test User","email":"invalid@example.test","password":"ValidPassword1!",
                 "roles":["RATE_MAKER","CUSTOMER"]}
                """;
        mvc.perform(post("/api/v1/auth/register").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .with(request -> { request.setRemoteAddr("192.0.2.1"); return request; })
                        .contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/register").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .header("X-Forwarded-For", "192.0.2.1").contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?",
                Integer.class, "invalid@example.test"));
    }

    @Test
    void localOtpIsSingleUseAndStoredOnlyAsHash() throws Exception {
        jdbc.update("INSERT INTO refresh_tokens (user_id, token_hash, token_family_id, revoked, created_at, expires_at) VALUES (1, 'test-hash', 'test-family', FALSE, CURRENT_TIMESTAMP, DATEADD('HOUR', 1, CURRENT_TIMESTAMP))");
        var csrf = csrf();
        MvcResult issued = issue(csrf);
        String challenge = JsonPath.read(issued.getResponse().getContentAsString(), "$.data.challengeId");
        String otp = JsonPath.read(issued.getResponse().getContentAsString(), "$.data.otp");
        assertTrue(otp.matches("[0-9]{6}"));
        assertEquals(SecureTokens.hash(challenge + "." + otp),
                jdbc.queryForObject("SELECT token_hash FROM password_reset_tokens", String.class));
        String wrong = otp.equals("000000") ? "000001" : "000000";
        submit(csrf, challenge, wrong).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/auth/reset-password").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()).contentType("application/json")
                        .content("{\"token\":\"" + challenge + "." + otp + "\",\"newPassword\":\"NewPassword1!\"}"))
                .andExpect(status().isBadRequest());
        submit(csrf, challenge, otp).andExpect(status().isOk());
        assertTrue(encoder.matches("NewPassword1!", jdbc.queryForObject("SELECT password FROM users WHERE id=1", String.class)));
        assertEquals(Boolean.TRUE, jdbc.queryForObject("SELECT revoked FROM refresh_tokens WHERE token_hash='test-hash'", Boolean.class));
        submit(csrf, challenge, otp).andExpect(status().isBadRequest());
    }

    @Test
    void localOtpExpiresAndLimitsAttempts() throws Exception {
        var csrf = csrf();
        MvcResult issued = issue(csrf);
        String challenge = JsonPath.read(issued.getResponse().getContentAsString(), "$.data.challengeId");
        String otp = JsonPath.read(issued.getResponse().getContentAsString(), "$.data.otp");
        jdbc.update("UPDATE password_reset_tokens SET expires_at = DATEADD('SECOND', -1, CURRENT_TIMESTAMP)");
        submit(csrf, challenge, otp).andExpect(status().isBadRequest());
        for (int i = 0; i < 4; i++) {
            submit(csrf, challenge, "999999").andExpect(status().isBadRequest());
        }
        submit(csrf, challenge, otp).andExpect(status().isTooManyRequests());
    }

    @Test
    void onlyDirectLoopbackWithCsrfIsAccepted() throws Exception {
        String body = "{\"email\":\"user@example.test\"}";
        mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        var csrf = csrf();
        mvc.perform(post("/api/v1/auth/forgot-password").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .with(request -> { request.setRemoteAddr("192.0.2.1"); return request; })
                        .contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/forgot-password").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .header("X-Forwarded-For", "192.0.2.1").contentType("application/json").content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingAndDisabledAccountsAreRejectedAndRequestsAreLimited() throws Exception {
        var csrf = csrf();
        String missing = "{\"email\":\"missing@example.test\"}";
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/v1/auth/forgot-password").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                            .contentType("application/json").content(missing)).andExpect(status().isNotFound());
        }
        mvc.perform(post("/api/v1/auth/forgot-password").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json").content(missing)).andExpect(status().isTooManyRequests());
        jdbc.update("UPDATE users SET enabled = FALSE WHERE id = 1");
        mvc.perform(post("/api/v1/auth/forgot-password").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json").content("{\"email\":\"user@example.test\"}"))
                .andExpect(status().isNotFound());
    }

    private Csrf csrf() throws Exception {
        MvcResult response = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        return new Csrf(response.getResponse().getCookie("XSRF-TOKEN"),
                JsonPath.read(response.getResponse().getContentAsString(), "$.data.token"));
    }

    private MvcResult issue(Csrf csrf) throws Exception {
        return mvc.perform(post("/api/v1/auth/forgot-password").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json").content("{\"email\":\"user@example.test\"}"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store")).andReturn();
    }

    private org.springframework.test.web.servlet.ResultActions submit(Csrf csrf, String challenge, String otp) throws Exception {
        return mvc.perform(post("/api/v1/auth/reset-password").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType("application/json").content("{\"challengeId\":\"" + challenge + "\",\"otp\":\"" + otp
                        + "\",\"newPassword\":\"NewPassword1!\"}"));
    }

    private record Csrf(Cookie cookie, String token) { }
}
