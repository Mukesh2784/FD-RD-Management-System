package com.bank.fd.auth.security;

import com.bank.fd.auth.entity.Role;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;

import static org.junit.jupiter.api.Assertions.*;

class JwtConfigTests {
    private JwtEncoder encoder;
    private JwtDecoder decoder;
    private RSAPublicKey publicKey;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        publicKey = (RSAPublicKey) pair.getPublic();
        JwtConfig config = new JwtConfig();
        encoder = config.jwtEncoder(pem("PRIVATE KEY", pair.getPrivate().getEncoded()),
                "test-key", (RSAPublicKey) pair.getPublic());
        decoder = config.jwtDecoder(new JWKSet(new RSAKey.Builder((RSAPublicKey) pair.getPublic()).keyID("test-key").build()));
    }

    @Test
    void generatedTokenHasExpectedClaimsAndValidSignature() {
        User user = new User();
        user.setId(101L);
        Role role = new Role();
        role.setRoleName("ROLE_CUSTOMER");
        user.setRoles(Set.of(role));
        Jwt jwt = decoder.decode(new JwtService(encoder, "test-key").createAccessToken(user));
        assertEquals("101", jwt.getSubject());
        assertEquals(List.of("ROLE_CUSTOMER"), jwt.getClaimAsStringList("roles"));
        assertEquals(900, jwt.getExpiresAt().getEpochSecond() - jwt.getIssuedAt().getEpochSecond());
        assertNotNull(jwt.getId());
    }

    @Test
    void rejectsExpiredTokensAndWrongIssuerOrAudience() {
        assertThrows(JwtException.class, () -> decoder.decode(token(JwtConfig.ISSUER, JwtConfig.AUDIENCE, Instant.now().minusSeconds(1))));
        assertThrows(JwtException.class, () -> decoder.decode(token("wrong", JwtConfig.AUDIENCE, Instant.now().plusSeconds(60))));
        assertThrows(JwtException.class, () -> decoder.decode(token(JwtConfig.ISSUER, "wrong", Instant.now().plusSeconds(60))));
    }

    @Test
    void rejectsTokenWithoutExpiry() {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).audience(List.of(JwtConfig.AUDIENCE))
                .subject("101").id("no-expiry").issuedAt(Instant.now()).build();
        String encoded = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-key").build(), claims)).getTokenValue();
        assertThrows(JwtException.class, () -> decoder.decode(encoded));
    }

    @Test
    void rejectsInvalidSignature() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        JwtDecoder other = new JwtConfig().jwtDecoder(new JWKSet(new RSAKey.Builder((RSAPublicKey) generator.generateKeyPair().getPublic()).keyID("test-key").build()));
        assertThrows(JwtException.class, () -> other.decode(token(JwtConfig.ISSUER, JwtConfig.AUDIENCE, Instant.now().plusSeconds(60))));
    }

    @Test
    void acceptsPreviousPublicKeyDuringRotation() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair previous = generator.generateKeyPair();
        JwtConfig config = new JwtConfig();
        JwtEncoder previousEncoder = config.jwtEncoder(pem("PRIVATE KEY", previous.getPrivate().getEncoded()),
                "old-key", (RSAPublicKey) previous.getPublic());
        JwtDecoder rotatingDecoder = config.jwtDecoder(new JWKSet(List.of(
                new RSAKey.Builder(publicKey).keyID("test-key").build(),
                new RSAKey.Builder((RSAPublicKey) previous.getPublic()).keyID("old-key").build())));
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(JwtConfig.ISSUER).audience(List.of(JwtConfig.AUDIENCE))
                .subject("101").id("old-token").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        String oldToken = previousEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("old-key").build(), claims)).getTokenValue();
        assertEquals("101", rotatingDecoder.decode(oldToken).getSubject());
        assertThrows(JwtException.class, () -> decoder.decode(oldToken));
    }

    private String token(String issuer, String audience, Instant expiry) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).audience(List.of(audience))
                .subject("101").id("test-id").issuedAt(Instant.now().minusSeconds(10)).expiresAt(expiry).build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-key").build(), claims)).getTokenValue();
    }

    private ByteArrayResource pem(String type, byte[] bytes) {
        String text = "-----BEGIN " + type + "-----\n" + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(bytes)
                + "\n-----END " + type + "-----";
        return new ByteArrayResource(text.getBytes(StandardCharsets.US_ASCII));
    }
}
