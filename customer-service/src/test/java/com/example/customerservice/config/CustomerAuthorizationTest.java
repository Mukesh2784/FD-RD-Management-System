package com.example.customerservice.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.Filter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomerAuthorizationTest {

    @Test
    void customerWritesRequireAnAuthorizedRole(@TempDir Path tempDir) throws Exception {
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair=generator.generateKeyPair();
        String pem="-----BEGIN PUBLIC KEY-----\n"
                +Base64.getMimeEncoder(64,new byte[]{'\n'}).encodeToString(keyPair.getPublic().getEncoded())
                +"\n-----END PUBLIC KEY-----\n";
        Path key=Files.writeString(tempDir.resolve("public.pem"),pem);

        try (AnnotationConfigWebApplicationContext context=new AnnotationConfigWebApplicationContext()){
            context.setServletContext(new MockServletContext());
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",Map.of(
                    "spring.security.oauth2.resourceserver.jwt.public-key-location",key.toUri().toString(),
                    "security.jwt.issuer","issuer",
                    "security.jwt.audience","audience")));
            context.register(TestConfiguration.class);
            context.refresh();
            Filter filter=context.getBean("springSecurityFilterChain",Filter.class);

            for (String role : List.of("ADMIN","ROLE_ADMIN","PRODUCT_ADMINISTRATOR","ROLE_PRODUCT_ADMINISTRATOR","CUSTOMER")){
                String token=token(keyPair,role);
                int expected=role.equals("CUSTOMER") ? 403 : 200;
                assertEquals(expected,request(filter,"POST","/api/v1/customers",token),role);
                assertEquals(expected,request(filter,"PUT","/api/v1/customers/C001",token),role);
                for (String action : List.of("verify-kyc","reject-kyc","activate","deactivate")){
                    assertEquals(expected,request(filter,"PATCH","/api/v1/customers/C001/"+action,token),role);
                }
            }
            assertEquals(401,request(filter,"POST","/api/v1/customers",null));
        }
    }

    private String token(KeyPair keyPair,String role) throws Exception {
        JWTClaimsSet claims=new JWTClaimsSet.Builder()
                .subject("customer").issuer("issuer").audience("audience")
                .claim("roles",List.of(role))
                .expirationTime(Date.from(Instant.now().plusSeconds(300))).build();
        SignedJWT jwt=new SignedJWT(new JWSHeader(JWSAlgorithm.RS256),claims);
        jwt.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
        return jwt.serialize();
    }

    private int request(Filter filter,String method,String path,String token) throws Exception {
        MockHttpServletRequest request=new MockHttpServletRequest(method,path);
        request.setServletPath(path);
        if (token!=null) request.addHeader("Authorization","Bearer "+token);
        MockHttpServletResponse response=new MockHttpServletResponse();
        filter.doFilter(request,response,new MockFilterChain());
        return response.getStatus();
    }

    @Configuration
    @EnableWebSecurity
    @Import(SecurityConfig.class)
    static class TestConfiguration {
    }
}
