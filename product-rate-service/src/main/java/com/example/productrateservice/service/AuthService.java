package com.example.productrateservice.service;


import com.example.productrateservice.dto.LoginRequest;
import com.example.productrateservice.dto.LoginResponse;
import com.example.productrateservice.security.JwtTokenService;

import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@Profile("demo")
public class AuthService {

    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public AuthService(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService) {

        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    public LoginResponse login(LoginRequest request) {

        UserDetails userDetails;

        try {
            userDetails = userDetailsService.loadUserByUsername(
                    request.getUsername()
            );
        } catch (Exception exception) {
            throw new BadCredentialsException(
                    "Invalid username or password");
        }

        if (!passwordEncoder.matches(
                request.getPassword(),
                userDetails.getPassword())) {

            throw new BadCredentialsException(
                    "Invalid username or password");
        }

        if (!userDetails.isEnabled()) {
            throw new BadCredentialsException(
                    "Invalid username or password");
        }

        String token = jwtTokenService.generateToken(userDetails);

        return new LoginResponse(token, "Bearer");
    }
}