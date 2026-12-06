package cn.tolim.brainid.platform.sdk.spring;

import cn.tolim.brainid.platform.sdk.client.BrainIdOidcClient;
import cn.tolim.brainid.platform.sdk.client.BrainIdOidcOperations;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcConfiguration;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdOAuthConfiguration;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdOAuthFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

import java.net.URI;

@AutoConfiguration
@EnableConfigurationProperties(BrainIdPlatformProperties.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(
        prefix = "brainid.platform",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class BrainIdPlatformAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    BrainIdOidcOperations brainIdOidcOperations(
            BrainIdPlatformProperties properties) {
        String discoveryUri = requireText(
                properties.discoveryUri(), "brainid.platform.discovery-uri");
        String clientId = requireText(
                properties.clientId(), "brainid.platform.client-id");
        OidcConfiguration configuration = BrainIdOidcClient.discover(
                URI.create(discoveryUri), clientId);
        BrainIdOidcClient.Builder builder = BrainIdOidcClient
                .builder(configuration)
                .clientId(clientId);
        if (properties.clientSecret() != null
                && !properties.clientSecret().isBlank()) {
            builder.clientSecret(properties.clientSecret());
        }
        return builder.build();
    }

    @Bean
    @ConditionalOnMissingBean
    BrainIdOAuthConfiguration brainIdOAuthConfiguration(
            BrainIdPlatformProperties properties,
            BrainIdOidcOperations oidc) {
        String redirectUri = requireText(
                properties.redirectUri(), "brainid.platform.redirect-uri");
        BrainIdOAuthConfiguration.Builder builder = BrainIdOAuthConfiguration
                .builder(oidc)
                .redirectUri(URI.create(redirectUri))
                .scopes(properties.scopes())
                .excludedPaths(properties.excludedPaths());
        if (properties.postLogoutRedirectUri() != null
                && !properties.postLogoutRedirectUri().isBlank()) {
            builder.postLogoutRedirectUri(
                    URI.create(properties.postLogoutRedirectUri()));
        }
        return builder.build();
    }

    @Bean
    @ConditionalOnMissingBean(name = "brainIdOAuthFilterRegistration")
    FilterRegistrationBean<BrainIdOAuthFilter> brainIdOAuthFilterRegistration(
            BrainIdOAuthConfiguration configuration) {
        FilterRegistrationBean<BrainIdOAuthFilter> registration =
                new FilterRegistrationBean<>(new BrainIdOAuthFilter(configuration));
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required");
        }
        return value;
    }
}