package com.example.depositaccountservice.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.DefaultCorsProcessor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    @Test
    void allowsLocalhostPreflightAndRejectsOtherOrigins() throws Exception {
        CorsConfigurationSource source = new SecurityConfig().corsConfigurationSource();
        DefaultCorsProcessor processor = new DefaultCorsProcessor();
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/v1/deposit-accounts");
        request.addHeader(HttpHeaders.ORIGIN, "http://localhost:5173");
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST");
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(processor.processRequest(source.getCorsConfiguration(request), request, response));
        assertEquals("http://localhost:5173", response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        assertEquals("3600", response.getHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE));

        MockHttpServletRequest rejected = new MockHttpServletRequest("OPTIONS", "/api/v1/deposit-accounts");
        rejected.addHeader(HttpHeaders.ORIGIN, "https://example.com");
        rejected.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST");
        assertFalse(processor.processRequest(source.getCorsConfiguration(rejected), rejected, new MockHttpServletResponse()));
    }

    @Test
    void verifiesRs256SignatureIssuerAndAudience() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        KeyPair otherKeyPair = generator.generateKeyPair();
        String pem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(keyPair.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----\n";
        JwtDecoder decoder = new SecurityConfig().jwtDecoder(
                new ByteArrayResource(pem.getBytes(StandardCharsets.UTF_8)), "issuer", "audience");

        assertEquals("customer", decoder.decode(token(keyPair, "issuer", "audience")).getSubject());
        assertThrows(JwtException.class, () -> decoder.decode(token(keyPair, "wrong-issuer", "audience")));
        assertThrows(JwtException.class, () -> decoder.decode(token(keyPair, "issuer", "wrong-audience")));
        assertThrows(JwtException.class, () -> decoder.decode(token(otherKeyPair, "issuer", "audience")));
    }

    private String token(KeyPair keyPair, String issuer, String audience) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("customer").issuer(issuer).audience(audience)
                .expirationTime(Date.from(Instant.now().plusSeconds(300))).build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
        return jwt.serialize();
    }
}
