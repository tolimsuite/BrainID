package cn.tolim.brainid.oapi.sdk.autoconfigure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.adapter.ServletFilter;
import cn.tolim.brainid.oapi.sdk.auth.Auth;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;

class AutoConfigurationTest {
    @Test
    void springAutoConfigurationRegistersAuthAndFilter() throws Exception {
        String resourceName = "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resourceName)) {
            assertNotNull(stream, "AutoConfiguration.imports resource must exist");
            String imports = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(imports.contains("cn.tolim.brainid.oapi.sdk.autoconfigure.AutoConfiguration"));
        }
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        try {
            Map<String, Object> props = new LinkedHashMap<>();
            props.put("brainid.auth-base-url", "https://auth.example.com/");
            props.put("brainid.app-code", "demo-app");
            props.put("brainid.client-id", "demo-client");
            props.put("brainid.client-secret", "demo-secret");
            props.put("brainid.redirect-uri", "https://app.example.com/auth/callback");
            props.put("brainid.post-logout-redirect-uri", "https://app.example.com/after");
            props.put("brainid.protocol", "oidc");
            props.put("brainid.session-ttl-seconds", "1234");
            props.put("brainid.introspection-enabled", "false");
            props.put("brainid.cookie-secure", "false");
            props.put("brainid.form-username-field", "user");
            props.put("brainid.form-password-field", "pass");
            props.put("brainid.form-subject-field", "uid");
            props.put("brainid.saml-name-id-format", "urn:custom:format");
            props.put("brainid.cas-service-url", "https://cas.example.com/service");
            props.put("brainid.saml-require-signature", "false");
            props.put("brainid.protected-prefixes", "/app,/admin");
            context.getEnvironment().getPropertySources()
                    .addFirst(new MapPropertySource("test-properties", props));
            context.register(AutoConfiguration.class);
            context.refresh();
            Auth auth = context.getBean(Auth.class);
            assertEquals("https://auth.example.com", auth.getConfig().getAuthBaseUrl());
            assertEquals("https://auth.example.com/connect/demo-app/authorize",
                    auth.getConfig().getAuthorizationEndpoint());
            assertEquals(1234L, auth.getConfig().getSessionTtlSeconds());
            assertFalse(auth.getConfig().isCookieSecure());
            assertEquals("user", auth.getConfig().getFormUsernameField());
            assertEquals("pass", auth.getConfig().getFormPasswordField());
            assertEquals("uid", auth.getConfig().getFormSubjectField());
            assertEquals("urn:custom:format", auth.getConfig().getSamlNameIdFormat());
            assertEquals("https://cas.example.com/service", auth.getConfig().getCasServiceUrl());
            assertFalse(auth.getConfig().isSamlRequireSignature());
            Map<String, FilterRegistrationBean> registrations =
                    context.getBeansOfType(FilterRegistrationBean.class);
            assertEquals(1, registrations.size());
            FilterRegistrationBean<?> registration = registrations.values().iterator().next();
            assertTrue(registration.getFilter() instanceof ServletFilter);
            ServletFilter filter = (ServletFilter) registration.getFilter();
            assertEquals(List.of("/app", "/admin"), filter.getProtectedPrefixes());
            assertTrue(registration.getUrlPatterns().contains("/*"));
            assertEquals(Ordered.HIGHEST_PRECEDENCE + 10, registration.getOrder());
            assertEquals("/logout/connect/back-channel/demo-app",
                    auth.getConfig().getLogoutNotificationPath());
        } finally {
            context.close();
        }
    }
}
