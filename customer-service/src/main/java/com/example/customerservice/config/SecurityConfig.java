package com.example.customerservice.config;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;


@Configuration
public class SecurityConfig {

    @Bean
    JwtDecoder jwtDecoder(@Value("${spring.security.oauth2.resourceserver.jwt.public-key-location}") Resource publicKeyResource,
            @Value("${security.jwt.issuer}") String issuer,
            @Value("${security.jwt.audience}") String audience) throws Exception {

        String pem;
        try (var inputStream=publicKeyResource.getInputStream()){
            pem=new String(inputStream.readAllBytes(),StandardCharsets.UTF_8);
        }

        pem=pem.replace("-----BEGIN PUBLIC KEY-----","")
                .replace("-----END PUBLIC KEY-----","")
                .replaceAll("\\s","");
        byte[] decoded=Base64.getDecoder().decode(pem);
        RSAPublicKey publicKey=(RSAPublicKey) KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(decoded));

        NimbusJwtDecoder decoder=NimbusJwtDecoder.withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256).build();

        OAuth2TokenValidator<Jwt> validators=new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
            new JwtClaimValidator<List<String>>("aud",aud->aud!=null&&aud.contains(audience)));

        decoder.setJwtValidator(validators);
        return decoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter(){

        JwtGrantedAuthoritiesConverter scopes=new JwtGrantedAuthoritiesConverter();

        JwtAuthenticationConverter converter=new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt->{
            List<GrantedAuthority> authorities=new ArrayList<>(scopes.convert(jwt));
            List<String> roles=jwt.getClaimAsStringList("roles");

            if(roles!=null) for(String role:roles){
                String normalizedRole = role.startsWith("ROLE_")
                        ? role.substring("ROLE_".length())
                        : role;
                if(List.of("ADMIN","PRODUCT_ADMINISTRATOR","CUSTOMER","DEPOSIT_CHECKER","DEPOSIT_STAFF","RATE_ADMIN").contains(normalizedRole))
                    authorities.add(new SimpleGrantedAuthority("ROLE_"+normalizedRole));
            }
            return authorities;
        });
        converter.setPrincipalClaimName("sub");
        return converter;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(){
        CorsConfiguration configuration=new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of(
                "http://localhost:*","http://127.0.0.1:*",
                "https://localhost:*","https://127.0.0.1:*"));
        configuration.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("*"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source=new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**",configuration);
        return source;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,JwtAuthenticationConverter converter,Environment environment) throws Exception {

        boolean demo=Arrays.asList(environment.getActiveProfiles()).contains("demo");

        http
             .cors(Customizer.withDefaults())
             .csrf(csrf->csrf.disable())
             .headers(headers->{
                if(demo) headers.frameOptions(
                        frame->frame.sameOrigin());
                  })
            .sessionManagement(
                    session->session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(auth->{
                auth.requestMatchers("/actuator/health").permitAll();

                if(demo) auth.requestMatchers("/h2-console","/h2-console/**").permitAll();

                auth.requestMatchers(HttpMethod.POST,
                        "/api/v1/customers").hasAnyRole("ADMIN","PRODUCT_ADMINISTRATOR");
                auth.requestMatchers(HttpMethod.PUT,
                        "/api/v1/customers/*").hasAnyRole("ADMIN","PRODUCT_ADMINISTRATOR");
                auth.requestMatchers(HttpMethod.PATCH,
                        "/api/v1/customers/**").hasAnyRole("ADMIN","PRODUCT_ADMINISTRATOR");
                auth.requestMatchers(HttpMethod.GET,
                        "/api/v1/customers","/api/v1/customers/**").authenticated();
                auth.anyRequest().denyAll();
            })
            .oauth2ResourceServer(
                    oauth2->oauth2.jwt(
                            jwt->jwt.jwtAuthenticationConverter(converter)));
        return http.build();
    }
}
