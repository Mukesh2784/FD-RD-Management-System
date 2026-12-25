package com.ltm.training.fixedandrecurring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterAll;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.BeforeEach;
import jakarta.servlet.http.Cookie;
import com.jayway.jsonpath.JsonPath;
import com.bank.fd.auth.service.RateLimitService;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "eureka.client.enabled=false",
})
@AutoConfigureMockMvc
class FixedandRecurringDepositeApplicationTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired RateLimitService rateLimitService;
    private static Path keyDirectory;
    private static Path publicKey;
    private static Path privateKey;

    @DynamicPropertySource
    static void keys(DynamicPropertyRegistry registry) throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        keyDirectory = Files.createTempDirectory("auth-test-keys-");
        publicKey = writePem("public.pem", "PUBLIC KEY", pair.getPublic().getEncoded());
        privateKey = writePem("private.pem", "PRIVATE KEY", pair.getPrivate().getEncoded());
        registry.add("auth.jwt.public-key", () -> publicKey.toUri().toString());
        registry.add("auth.jwt.private-key", () -> privateKey.toUri().toString());
        registry.add("auth.jwt.key-id", () -> "test-key");
    }

    private static Path writePem(String filename, String type, byte[] bytes) throws IOException {
        String pem = "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(bytes)
                + "\n-----END " + type + "-----\n";
        return Files.writeString(keyDirectory.resolve(filename), pem, StandardCharsets.US_ASCII);
    }

    @AfterAll
    static void removeKeys() throws IOException {
        Files.deleteIfExists(privateKey);
        Files.deleteIfExists(publicKey);
        Files.deleteIfExists(keyDirectory);
    }

    @Test
    void contextLoads() {
    }

    @Test
    void localOtpEndpointsAreDeniedWithoutLocalMode() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie cookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        mvc.perform(post("/api/v1/auth/dev/forgot-password").cookie(cookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content("{\"email\":\"user@example.test\"}"))
                .andExpect(status().isUnauthorized());
    }

    @BeforeEach
    void setupDatabase() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS authentication_rate_limits (bucket_key VARCHAR(64) PRIMARY KEY, window_start TIMESTAMP NOT NULL, attempts INT NOT NULL)");
        jdbc.update("DELETE FROM authentication_rate_limits");
        jdbc.update("DELETE FROM authentication_audit");
        jdbc.update("DELETE FROM password_reset_tokens");
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM roles");
        jdbc.update("DELETE FROM users");
        jdbc.update("INSERT INTO roles (id, role_name) VALUES (1, 'ROLE_CUSTOMER')");
        jdbc.update("INSERT INTO users (id, full_name, email, password, enabled, account_non_locked, failed_login_attempts, created_at, updated_at) VALUES (1, 'Example User', 'user@example.test', ?, TRUE, TRUE, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", encoder.encode("ValidPassword1!"));
        jdbc.update("INSERT INTO user_roles (user_id, role_id) VALUES (1, 1)");
        jdbc.execute("ALTER TABLE users ALTER COLUMN id RESTART WITH 2");
    }

    @Test
    void registrationCreatesCustomerAndAllowsLogin() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        String body = "{\"fullName\":\"  New Customer  \",\"email\":\"NEW@example.test\",\"password\":\"ValidPassword1!\"}";
        mvc.perform(post("/api/v1/auth/register").contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/register").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.fullName").value("New Customer"))
                .andExpect(jsonPath("$.data.email").value("new@example.test"))
                .andExpect(jsonPath("$.data.roles[0]").value("ROLE_CUSTOMER"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
        String hash = jdbc.queryForObject("SELECT password FROM users WHERE email = ?", String.class, "new@example.test");
        assertNotEquals("ValidPassword1!", hash);
        assertTrue(encoder.matches("ValidPassword1!", hash));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM user_roles ur JOIN users u ON ur.user_id=u.id JOIN roles r ON ur.role_id=r.id WHERE u.email=? AND r.role_name='ROLE_CUSTOMER'", Integer.class, "new@example.test"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM authentication_audit a JOIN users u ON a.user_id=u.id WHERE a.event_type='REGISTER' AND u.email=?", Integer.class, "new@example.test"));
        mvc.perform(post("/api/v1/auth/login").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content("{\"email\":\"new@example.test\",\"password\":\"ValidPassword1!\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.roles[0]").value("ROLE_CUSTOMER"));
    }

    @Test
    void loginReturnsAllRolesPersistedForTheAccount() throws Exception {
        jdbc.update("INSERT INTO roles (id, role_name) VALUES (2, 'ROLE_AUDITOR')");
        jdbc.update("INSERT INTO user_roles (user_id, role_id) VALUES (1, 2)");
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");

        mvc.perform(post("/api/v1/auth/login").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json")
                        .content("{\"email\":\"user@example.test\",\"password\":\"ValidPassword1!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.roles.length()").value(2))
                .andExpect(jsonPath("$.data.user.roles[0]").value("ROLE_AUDITOR"))
                .andExpect(jsonPath("$.data.user.roles[1]").value("ROLE_CUSTOMER"));
    }

    @Test
    void registrationRejectsDuplicateEmailInvalidDetailsAndExcessRequests() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        String duplicate = "{\"fullName\":\"Customer\",\"email\":\"USER@example.test\",\"password\":\"ValidPassword1!\"}";
        mvc.perform(post("/api/v1/auth/register").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content(duplicate))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("EMAIL_ALREADY_EXISTS"));
        for (String invalid : new String[]{
                "{\"fullName\":\" \",\"email\":\"new@example.test\",\"password\":\"ValidPassword1!\"}",
                "{\"fullName\":\"New\",\"email\":\"not-an-email\",\"password\":\"ValidPassword1!\"}",
                "{\"fullName\":\"New\",\"email\":\"new@example.test\",\"password\":\"weak\"}",
                "{\"fullName\":\"New\",\"email\":\"new@example.test\",\"password\":\"A1!\"}"}) {
            mvc.perform(post("/api/v1/auth/register").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                            .contentType("application/json").content(invalid))
                    .andExpect(status().isBadRequest());
        }
        for (int i = 0; i < 7; i++) {
            mvc.perform(post("/api/v1/auth/register").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                            .contentType("application/json").content(duplicate))
                    .andExpect(status().isConflict());
        }
        mvc.perform(post("/api/v1/auth/register").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content(duplicate))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void registrationCannotAssignPrivilegedRole() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        mvc.perform(post("/api/v1/auth/register").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json")
                        .content("{\"fullName\":\"New Customer\",\"email\":\"new@example.test\",\"password\":\"ValidPassword1!\",\"roles\":[\"ROLE_ADMIN\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ROLE_SELECTION_DISABLED"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?",
                Integer.class, "new@example.test"));
    }

    @Test
    void registrationFailsSafelyWhenCustomerRoleIsMissing() throws Exception {
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM roles");
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        mvc.perform(post("/api/v1/auth/register").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json")
                        .content("{\"fullName\":\"New Customer\",\"email\":\"new@example.test\",\"password\":\"ValidPassword1!\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Internal server error"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, "new@example.test"));
    }

    @Test
    void concurrentRegistrationCreatesOnlyOneAccount() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        var executor = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            ArrayList<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return mvc.perform(post("/api/v1/auth/register").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                                    .contentType("application/json")
                                    .content("{\"fullName\":\"New Customer\",\"email\":\"new@example.test\",\"password\":\"ValidPassword1!\"}"))
                            .andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            assertEquals(java.util.Set.of(201, 409), java.util.Set.of(results.get(0).get(), results.get(1).get()));
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, "new@example.test"));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void loginRefreshReuseAndLogoutAreProtected() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"email\":\"user@example.test\",\"password\":\"ValidPassword1!\"}"))
                .andExpect(status().isForbidden());
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        assertNotNull(csrfCookie);
        assertTrue(csrfResult.getResponse().getHeader("Set-Cookie").contains("Secure"));
        MvcResult login = mvc.perform(post("/api/v1/auth/login").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json")
                        .content("{\"email\":\"user@example.test\",\"password\":\"ValidPassword1!\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.roles[0]").value("ROLE_CUSTOMER")).andReturn();
        Cookie refreshCookie = login.getResponse().getCookie("refresh_token");
        assertNotNull(refreshCookie);
        assertTrue(refreshCookie.isHttpOnly());
        assertTrue(refreshCookie.getSecure());
        String access = JsonPath.read(login.getResponse().getContentAsString(), "$.data.accessToken");
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value("user@example.test"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isForbidden());
        MvcResult rotated = mvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie, csrfCookie)
                        .header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isOk()).andReturn();
        Cookie nextCookie = rotated.getResponse().getCookie("refresh_token");
        assertNotEquals(refreshCookie.getValue(), nextCookie.getValue());
        mvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie, csrfCookie).header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").cookie(nextCookie, csrfCookie).header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + access)
                        .cookie(nextCookie, csrfCookie).header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownAndKnownBadCredentialsMatchAndProtectedApiRequiresToken() throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(result.getResponse().getContentAsString(), "$.data.token");
        for (String email : new String[]{"user@example.test", "unknown@example.test"}) {
            mvc.perform(post("/api/v1/auth/login").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                            .contentType("application/json")
                            .content("{\"email\":\"" + email + "\",\"password\":\"wrong\"}"))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("Invalid credentials"));
        }
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesLiveSessionAndClearsCookie() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        MvcResult login = mvc.perform(post("/api/v1/auth/login").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content("{\"email\":\"user@example.test\",\"password\":\"ValidPassword1!\"}"))
                .andExpect(status().isOk()).andReturn();
        Cookie refreshCookie = login.getResponse().getCookie("refresh_token");
        String access = JsonPath.read(login.getResponse().getContentAsString(), "$.data.accessToken");
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + access)
                        .cookie(refreshCookie, csrfCookie).header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
        mvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie, csrfCookie).header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + access)).andExpect(status().isOk());
    }

    @Test
    void passwordResetIsDisabledOutsideLocalMode() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        mvc.perform(post("/api/v1/auth/forgot-password").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content("{\"email\":\"user@example.test\"}"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.data").doesNotExist());
        mvc.perform(post("/api/v1/auth/reset-password").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content("{\"challengeId\":\"" + "a".repeat(43)
                                + "\",\"otp\":\"123456\",\"newPassword\":\"NewPassword1!\"}"))
                .andExpect(status().isServiceUnavailable());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM password_reset_tokens", Integer.class));
    }

    @Test
    void locksAccountAfterRepeatedFailuresAndRejectsRoleWithoutAdmin() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrf = JsonPath.read(csrfResult.getResponse().getContentAsString(), "$.data.token");
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                            .contentType("application/json").content("{\"email\":\"user@example.test\",\"password\":\"wrong\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/login").cookie(csrfCookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content("{\"email\":\"user@example.test\",\"password\":\"ValidPassword1!\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/v3/api-docs").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/v3/api-docs").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_DEPOSIT_STAFF"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/v3/api-docs").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void publicKeyAndCorsAreAvailableOnlyAsConfigured() throws Exception {
        mvc.perform(get("/api/v1/auth/jwks")).andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
        mvc.perform(options("/api/v1/auth/login").header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,x-xsrf-token"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/v1/auth/login").header("Origin", "https://untrusted.example.test")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rateLimitCountsConcurrentAttemptsAtomically() throws Exception {
        var executor = Executors.newFixedThreadPool(10);
        var start = new CountDownLatch(1);
        try {
            ArrayList<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return rateLimitService.allow("test", "same-peer", 5, Duration.ofMinutes(1));
                }));
            }
            start.countDown();
            int allowed = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) allowed++;
            }
            assertEquals(5, allowed);
        } finally {
            executor.shutdownNow();
        }
    }
}
