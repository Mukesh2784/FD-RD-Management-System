package com.example.customerservice.config;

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
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigTest {

    @Test
    void verifiesRs256SignatureIssuerAndAudience() throws Exception {
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair=generator.generateKeyPair();
        KeyPair otherKeyPair=generator.generateKeyPair();
        String pem="-----BEGIN PUBLIC KEY-----\n"
                +Base64.getMimeEncoder(64,new byte[]{'\n'}).encodeToString(keyPair.getPublic().getEncoded())
                +"\n-----END PUBLIC KEY-----\n";
        JwtDecoder decoder=new SecurityConfig().jwtDecoder(
                new ByteArrayResource(pem.getBytes(StandardCharsets.UTF_8)),"issuer","audience");

        assertEquals("customer",decoder.decode(token(keyPair,"issuer","audience")).getSubject());
        assertThrows(JwtException.class,()->decoder.decode(token(keyPair,"wrong-issuer","audience")));
        assertThrows(JwtException.class,()->decoder.decode(token(keyPair,"issuer","wrong-audience")));
        assertThrows(JwtException.class,()->decoder.decode(token(otherKeyPair,"issuer","audience")));
    }

    private String token(KeyPair keyPair,String issuer,String audience) throws Exception {
        JWTClaimsSet claims=new JWTClaimsSet.Builder()
                .subject("customer").issuer(issuer).audience(audience)
                .expirationTime(Date.from(Instant.now().plusSeconds(300))).build();
        SignedJWT jwt=new SignedJWT(new JWSHeader(JWSAlgorithm.RS256),claims);
        jwt.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
        return jwt.serialize();
    }
}
