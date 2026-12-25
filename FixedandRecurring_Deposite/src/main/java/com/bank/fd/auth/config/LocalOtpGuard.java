package com.bank.fd.auth.config;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
public class LocalOtpGuard {
    public LocalOtpGuard(Environment environment) {
        boolean enabled = environment.getProperty("auth.local-otp.enabled", Boolean.class, false);
        boolean registrationRolesEnabled = environment.getProperty(
                "auth.local-registration-roles.enabled", Boolean.class, false);
        String[] profiles = environment.getActiveProfiles();
        boolean localProfile = Arrays.asList(profiles).contains("local-otp");
        if (enabled != localProfile || (enabled && (profiles.length != 1
                || !"127.0.0.1".equals(environment.getProperty("server.address"))))) {
            throw new IllegalStateException(
                    "Local OTP requires only the local-otp profile, explicit enablement, and server.address=127.0.0.1");
        }
        if (registrationRolesEnabled && !enabled) {
            throw new IllegalStateException(
                    "Local registration roles require local OTP mode and server.address=127.0.0.1");
        }
    }
}
