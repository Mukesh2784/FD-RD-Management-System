package com.example.productrateservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Arrays;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            Environment environment) throws Exception {
        boolean demoMode = Arrays.asList(environment.getActiveProfiles()).contains("demo");
        http
                .csrf(csrf -> csrf.disable())
                .headers(headers -> {if (demoMode) {
                        headers.frameOptions(frame -> frame.sameOrigin());
                    }
                })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {auth.requestMatchers("/actuator/health")
                            .permitAll();
                    if (demoMode) {
                        auth.requestMatchers(   "/h2-console","/h2-console/**")
                                .permitAll();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/login")
                                .permitAll();
                    }
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/deposit-products", "/api/v1/deposit-products/**")
                            .authenticated();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/deposit-products")
                            .hasRole("PRODUCT_ADMIN");
                    auth.requestMatchers(HttpMethod.PUT, "/api/v1/deposit-products/**")
                            .hasRole("PRODUCT_ADMIN");
                    auth.requestMatchers(HttpMethod.PATCH, "/api/v1/deposit-products/**")
                            .hasRole("PRODUCT_ADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/rate-versions")
                            .hasRole("RATE_MAKER");
                    auth.requestMatchers(HttpMethod.PATCH, "/api/v1/rate-versions/*/submit")
                            .hasRole("RATE_MAKER");
                    auth.requestMatchers(HttpMethod.PATCH, "/api/v1/rate-versions/*/approve", "/api/v1/rate-versions/*/reject")
                            .hasRole("RATE_CHECKER");
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/rate-versions/applicable")
                            .hasAnyRole("CUSTOMER", "PRODUCT_ADMIN", "RATE_MAKER", "RATE_CHECKER", "AUDITOR");
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/rate-versions", "/api/v1/rate-versions/**")
                            .hasAnyRole("RATE_MAKER", "RATE_CHECKER", "AUDITOR");
                    auth.anyRequest().denyAll();
                })
                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }
}