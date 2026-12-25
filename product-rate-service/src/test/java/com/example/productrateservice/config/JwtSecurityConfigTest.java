package com.example.productrateservice.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtSecurityConfigTest {

    @Test
    void verifiesExternalTokensWithOnlyThePublicKeyAndConfiguredClaims(@TempDir Path directory) throws Exception {
        RSAKey signingKey = new RSAKeyGenerator(2048).generate();
        String encodedKey = Base64.getMimeEncoder(64, new byte[]{'\n'})
                .encodeToString(signingKey.toRSAPublicKey().getEncoded());
        Path publicKey = Files.writeString(directory.resolve("public.pem"),
                "-----BEGIN PUBLIC KEY-----\n" + encodedKey + "\n-----END PUBLIC KEY-----\n");

        new ApplicationContextRunner()
                .withUserConfiguration(JwtSecurityConfig.class)
                .withPropertyValues(
                        "spring.security.oauth2.resourceserver.jwt.public-key-location=" + publicKey.toUri(),
                        "security.jwt.issuer=issuer",
                        "security.jwt.audience=platform")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    JwtDecoder decoder = context.getBean(JwtDecoder.class);
                    var token = decoder.decode(signedToken(signingKey, "issuer", "platform"));
                    var authentication = context.getBean(JwtAuthenticationConverter.class).convert(token);

                    assertThat(authentication.getName()).isEqualTo("operator");
                    assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                            .filteredOn(authority -> authority.startsWith("ROLE_") || authority.startsWith("SCOPE_"))
                            .containsExactlyInAnyOrder(
                                    "ROLE_ADMIN", "ROLE_PRODUCT_ADMINISTRATOR", "ROLE_RATE_MAKER", "SCOPE_rates");
                    assertThatThrownBy(() -> decoder.decode(signedToken(signingKey, "wrong-issuer", "platform")))
                            .isInstanceOf(JwtException.class);
                    assertThatThrownBy(() -> decoder.decode(signedToken(signingKey, "issuer", "wrong-audience")))
                            .isInstanceOf(JwtException.class);
                    RSAKey otherKey = new RSAKeyGenerator(2048).generate();
                    assertThatThrownBy(() -> decoder.decode(signedToken(otherKey, "issuer", "platform")))
                            .isInstanceOf(JwtException.class);
                });
    }

    private String signedToken(RSAKey key, String issuer, String audience) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("operator")
                .issuer(issuer)
                .audience(audience)
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .claim("roles", List.of("ADMIN", "ROLE_PRODUCT_ADMINISTRATOR", "RATE_MAKER", "UNRECOGNIZED"))
                .claim("scope", "rates")
                .build();
        SignedJWT token = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        token.sign(new RSASSASigner(key));
        return token.serialize();
    }
}
