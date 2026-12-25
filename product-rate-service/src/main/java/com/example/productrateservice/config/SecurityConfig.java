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
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            Environment environment,
            CorsConfigurationSource corsConfigurationSource) throws Exception {
        boolean demoMode = Arrays.asList(environment.getActiveProfiles()).contains("demo");
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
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
                    }
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/deposit-products", "/api/v1/deposit-products/**")
                            .authenticated();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/deposit-products")
                            .hasAnyRole("ADMIN","PRODUCT_ADMINISTRATOR");
                    auth.requestMatchers(HttpMethod.PUT, "/api/v1/deposit-products/**")
                            .hasAnyRole("ADMIN","PRODUCT_ADMINISTRATOR");
                    auth.requestMatchers(HttpMethod.PATCH, "/api/v1/deposit-products/**")
                            .hasAnyRole("ADMIN","PRODUCT_ADMINISTRATOR");
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/rate-versions")
                            .hasRole("RATE_MAKER");
                    auth.requestMatchers(HttpMethod.PATCH, "/api/v1/rate-versions/*/submit")
                            .hasRole("RATE_MAKER");
                    auth.requestMatchers(HttpMethod.PATCH, "/api/v1/rate-versions/*/approve", "/api/v1/rate-versions/*/reject")
                            .hasRole("RATE_CHECKER");
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/rate-versions/applicable")
                            .hasAnyRole("CUSTOMER", "PRODUCT_ADMINISTRATOR", "RATE_MAKER", "RATE_CHECKER");
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/rate-versions", "/api/v1/rate-versions/**")
                            .hasAnyRole("PRODUCT_ADMINISTRATOR", "RATE_MAKER", "RATE_CHECKER");
                    auth.anyRequest().denyAll();
                })
                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of(
                "http://localhost:*",
                "http://127.0.0.1:*",
                "https://localhost:*",
                "https://127.0.0.1:*",
                "http://localhost:3000",
                "http://localhost:5173"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("*"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}