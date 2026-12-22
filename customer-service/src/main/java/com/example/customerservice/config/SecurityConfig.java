package com.example.customerservice.config;

import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
    JwtDecoder jwtDecoder(@Value("${security.jwt.secret}") String secret,
            @Value("${security.jwt.issuer}") String issuer,
            @Value("${security.jwt.audience}") String audience){

        byte[] bytes=secret.getBytes(StandardCharsets.UTF_8);

        if(bytes.length<32) throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");

        SecretKey key=new SecretKeySpec(bytes,"HmacSHA256");

        NimbusJwtDecoder decoder=NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();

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
                if(List.of("PRODUCT_ADMIN","RATE_MAKER","RATE_CHECKER","CUSTOMER","AUDITOR").contains(role))
                    authorities.add(new SimpleGrantedAuthority("ROLE_"+role));
            }
            return authorities;
        });
        converter.setPrincipalClaimName("sub");
        return converter;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http,JwtAuthenticationConverter converter,Environment environment) throws Exception {

        boolean demo=Arrays.asList(environment.getActiveProfiles()).contains("demo");

        http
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
                        "/api/v1/customers").hasRole("PRODUCT_ADMIN");
                auth.requestMatchers(HttpMethod.PUT,
                        "/api/v1/customers/*").hasRole("PRODUCT_ADMIN");
                auth.requestMatchers(HttpMethod.PATCH,
                        "/api/v1/customers/**").hasRole("PRODUCT_ADMIN");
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
