package com.bank.fd.auth.security;

import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.JWKSet;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.ArrayList;

@Configuration
public class JwtConfig {
    public static final String ISSUER = "fd-rd-auth-service";
    public static final String AUDIENCE = "fd-rd-platform";

    @Bean
    RSAPublicKey jwtPublicKey(@Value("${auth.jwt.public-key}") Resource resource)
            throws IOException, GeneralSecurityException {
        return readPublicKey(resource);
    }

    private RSAPublicKey readPublicKey(Resource resource) throws IOException, GeneralSecurityException {
        RSAPublicKey key = (RSAPublicKey) KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(readPem(resource, "PUBLIC KEY")));
        if (key.getModulus().bitLength() < 2048) {
            throw new IllegalArgumentException("RSA key must be at least 2048 bits");
        }
        return key;
    }

    @Bean
    JWKSet verificationJwkSet(RSAPublicKey publicKey, @Value("${auth.jwt.key-id}") String keyId,
                              @Value("${auth.jwt.previous-public-key:}") String previousPath,
                              @Value("${auth.jwt.previous-key-id:}") String previousId,
                              ResourceLoader resources) throws IOException, GeneralSecurityException {
        if (keyId.isBlank() || previousPath.isBlank() != previousId.isBlank()
                || (!previousId.isBlank() && previousId.equals(keyId))) {
            throw new IllegalArgumentException("Invalid JWT verification key configuration");
        }
        var keys = new ArrayList<com.nimbusds.jose.jwk.JWK>();
        keys.add(publicJwk(publicKey, keyId));
        if (!previousPath.isBlank()) {
            keys.add(publicJwk(readPublicKey(resources.getResource(previousPath)), previousId));
        }
        return new JWKSet(keys);
    }

    private RSAKey publicJwk(RSAPublicKey key, String id) {
        return new RSAKey.Builder(key).keyID(id).algorithm(com.nimbusds.jose.JWSAlgorithm.RS256)
                .keyUse(com.nimbusds.jose.jwk.KeyUse.SIGNATURE).build();
    }

    @Bean
    JwtEncoder jwtEncoder(@Value("${auth.jwt.private-key}") Resource resource,
                          @Value("${auth.jwt.key-id}") String keyId,
                          RSAPublicKey publicKey) throws IOException, GeneralSecurityException {
        RSAPrivateKey privateKey = (RSAPrivateKey) KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(readPem(resource, "PRIVATE KEY")));
        if (keyId.isBlank() || !publicKey.getModulus().equals(privateKey.getModulus())) {
            throw new IllegalArgumentException("JWT key ID must be set and RSA keys must match");
        }
        RSAKey jwk = new RSAKey.Builder(publicKey).privateKey(privateKey).keyID(keyId).build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
    }

    @Bean
    JwtDecoder jwtDecoder(JWKSet verificationJwkSet) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSource(new ImmutableJWKSet<>(verificationJwkSet))
                .jwsAlgorithm(SignatureAlgorithm.RS256).build();
        OAuth2TokenValidator<Jwt> requiredClaims = jwt ->
                jwt.getAudience() != null && jwt.getAudience().contains(AUDIENCE)
                        && jwt.getExpiresAt() != null && jwt.getIssuedAt() != null
                        && jwt.getSubject() != null && !jwt.getSubject().isBlank()
                        && jwt.getId() != null && !jwt.getId().isBlank()
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Missing or invalid claims", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO), new JwtIssuerValidator(ISSUER), requiredClaims));
        return decoder;
    }

    private byte[] readPem(Resource resource, String type) throws IOException {
        String pem = new String(resource.getContentAsByteArray(), StandardCharsets.US_ASCII);
        String base64 = pem.replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "").replaceAll("\\s", "");
        return Base64.getDecoder().decode(base64);
    }
}
