package com.example.customerservice.config;

import jakarta.servlet.Filter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;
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

import static org.junit.jupiter.api.Assertions.*;

class CorsSecurityTest {

    @Test
    void preflightAllowsLocalFrontendButNotOtherOrigins(@TempDir Path tempDir) throws Exception {
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        String pem="-----BEGIN PUBLIC KEY-----\n"
                +Base64.getMimeEncoder(64,new byte[]{'\n'}).encodeToString(generator.generateKeyPair().getPublic().getEncoded())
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
            MockHttpServletResponse allowed=preflight(filter,"http://localhost:3000","GET");
            assertEquals(200,allowed.getStatus());
            assertEquals("http://localhost:3000",allowed.getHeader("Access-Control-Allow-Origin"));
            assertTrue(allowed.getHeader("Access-Control-Allow-Headers").toLowerCase().contains("authorization"));
            assertNull(allowed.getHeader("Access-Control-Allow-Credentials"));

            for (String method : new String[]{"POST","PUT","PATCH","DELETE"}){
                MockHttpServletResponse response=preflight(filter,"http://localhost:5173",method);
                assertEquals(200,response.getStatus());
                assertEquals("http://localhost:5173",response.getHeader("Access-Control-Allow-Origin"));
                assertTrue(response.getHeader("Access-Control-Allow-Methods").contains(method));
            }
            assertEquals(200,preflight(filter,"http://127.0.0.1:3000","GET").getStatus());
            assertEquals(200,preflight(filter,"https://localhost:3000","GET").getStatus());

            MockHttpServletResponse rejected=preflight(filter,"https://example.com","GET");
            assertEquals(403,rejected.getStatus());
            assertNull(rejected.getHeader("Access-Control-Allow-Origin"));

            MockHttpServletRequest get=new MockHttpServletRequest("GET","/api/v1/customers");
            get.addHeader("Origin","http://localhost:3000");
            MockHttpServletResponse unauthorized=new MockHttpServletResponse();
            filter.doFilter(get,unauthorized,new MockFilterChain());
            assertEquals(401,unauthorized.getStatus());
            assertEquals("http://localhost:3000",unauthorized.getHeader("Access-Control-Allow-Origin"));
        }
    }

    private MockHttpServletResponse preflight(Filter filter,String origin,String method) throws Exception {
        MockHttpServletRequest request=new MockHttpServletRequest("OPTIONS","/api/v1/customers");
        request.addHeader("Origin",origin);
        request.addHeader("Access-Control-Request-Method",method);
        request.addHeader("Access-Control-Request-Headers","authorization,content-type");
        MockHttpServletResponse response=new MockHttpServletResponse();
        filter.doFilter(request,response,new MockFilterChain());
        return response;
    }

    @Configuration
    @EnableWebSecurity
    @Import(SecurityConfig.class)
    static class TestConfiguration {
    }
}
