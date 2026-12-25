package com.example.interestmaturityservice.config;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public JwtDecoder decoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.public-key-location}") Resource publicKeyResource,
            @Value("${security.jwt.issuer}") String issuer,
            @Value("${security.jwt.audience}") String audience) throws Exception {
        String pem;
        try (var inputStream = publicKeyResource.getInputStream()) {
            pem = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
        pem = pem.replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s", "");
        byte[] decoded = Base64.getDecoder().decode(pem);
        X509EncodedKeySpec keySpec = new X509EncodedKeySpec(decoded);
        RSAPublicKey publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(keySpec);
        NimbusJwtDecoder nimbusJwtDecoder = NimbusJwtDecoder
                .withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        nimbusJwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
                new JwtClaimValidator<List<String>>("aud", aud -> aud != null && aud.contains(audience))));
        return nimbusJwtDecoder;
    }

    @Bean
    public JwtAuthenticationConverter converter() {

        JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();

        JwtAuthenticationConverter jwtAuthenticationConverter = new JwtAuthenticationConverter();

        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<GrantedAuthority> result = new ArrayList<>(scopes.convert(jwt));

            List<String> roles = jwt.getClaimAsStringList("roles");

            if (roles != null) for (String role : roles) {
                String normalizedRole = role.startsWith("ROLE_")
                        ? role.substring("ROLE_".length())
                        : role;
                if (List.of("ADMIN", "CUSTOMER", "DEPOSIT_CHECKER", "DEPOSIT_STAFF", "RATE_ADMIN").contains(normalizedRole))
                    result.add(new SimpleGrantedAuthority("ROLE_" + normalizedRole));
            }
            return result;
        });
        jwtAuthenticationConverter.setPrincipalClaimName("sub");
        return jwtAuthenticationConverter;
    }

    @Bean
    public SecurityFilterChain chain(HttpSecurity http, JwtAuthenticationConverter converter, Environment env) throws Exception {
        boolean demo = Arrays.asList(env.getActiveProfiles()).contains("demo");
        http
                .csrf(csrf -> csrf.disable())
                .headers(h -> {
                    if (demo) h.frameOptions(f -> f.sameOrigin());
                })
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> {
                    a.requestMatchers("/actuator/health").permitAll();
                    if (demo) a.requestMatchers("/h2-console", "/h2-console/**").permitAll();
                    a.requestMatchers(HttpMethod.POST,
                            "/api/v1/maturity/calculate/**").hasAnyRole("ADMIN", "DEPOSIT_STAFF");
                    a.requestMatchers(HttpMethod.GET,
                            "/api/v1/maturity/history/**").hasAnyRole("ADMIN", "DEPOSIT_STAFF", "DEPOSIT_CHECKER");
                    a.anyRequest().denyAll();
                })
                .oauth2ResourceServer(o ->
                        o.jwt(j -> j.jwtAuthenticationConverter(converter)));
        return http.build();
    }
}
