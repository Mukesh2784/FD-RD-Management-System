package com.example.transactionpaymentservice.config;

import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
   public JwtDecoder decoder(@Value("${security.jwt.secret}") String secret,
                             @Value("${security.jwt.issuer}") String issuer,
                             @Value("${security.jwt.audience}") String audience) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) throw new IllegalStateException("JWT_SECRET must contain at least 32 bytes");
        NimbusJwtDecoder nimbusJwtDecoder = NimbusJwtDecoder
                .withSecretKey(new SecretKeySpec(bytes, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256)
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
                if (List.of("PRODUCT_ADMIN", "RATE_MAKER", "RATE_CHECKER", "CUSTOMER", "AUDITOR").contains(role))
                    result.add(new SimpleGrantedAuthority("ROLE_" + role));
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
                    a.requestMatchers(
                            "/actuator/health").permitAll();
                    if (demo) a.requestMatchers(
                            "/h2-console", "/h2-console/**").permitAll();
                    a.requestMatchers(HttpMethod.POST,
                            "/api/v1/transactions").hasRole("PRODUCT_ADMIN");
                    a.requestMatchers(HttpMethod.GET,
                            "/api/v1/transactions/**").hasRole("PRODUCT_ADMIN");
                    a.anyRequest().denyAll();
                })
                .oauth2ResourceServer(
                        o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)));
        return http.build();
    }
}
