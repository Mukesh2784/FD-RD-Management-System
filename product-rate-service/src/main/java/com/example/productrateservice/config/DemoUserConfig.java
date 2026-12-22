package com.example.productrateservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

@Configuration
@Profile("demo")
public class DemoUserConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(
            PasswordEncoder passwordEncoder,
            @Value("${security.demo.password}") String demoPassword) {

        if (demoPassword == null || demoPassword.length() < 12) {
            throw new IllegalStateException(
                    "DEMO_PASSWORD must contain at least 12 characters");
        }

        String encodedPassword = passwordEncoder.encode(demoPassword);

        return new InMemoryUserDetailsManager(

                User.withUsername("admin001")
                        .password(encodedPassword)
                        .roles("PRODUCT_ADMIN")
                        .build(),

                User.withUsername("maker001")
                        .password(encodedPassword)
                        .roles("RATE_MAKER")
                        .build(),

                User.withUsername("checker001")
                        .password(encodedPassword)
                        .roles("RATE_CHECKER")
                        .build()
        );
    }
}
