package com.bank.fd.auth.service;

import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.security.JwtConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class JwtService {
    public static final long EXPIRATION_SECONDS = 900;
    private final JwtEncoder encoder;
    private final String keyId;

    public JwtService(JwtEncoder encoder, @Value("${auth.jwt.key-id}") String keyId) {
        this.encoder = encoder;
        this.keyId = keyId;
    }

    public String createAccessToken(User user) {
        Instant now = Instant.now();
        List<String> roles = user.getRoles().stream().map(role -> role.getRoleName()).sorted().toList();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .audience(List.of(JwtConfig.AUDIENCE))
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(EXPIRATION_SECONDS))
                .id(UUID.randomUUID().toString())
                .claim("user_id", user.getId())
                .claim("roles", roles)
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(keyId).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
