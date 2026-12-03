package cn.tolim.brainid.platform.sdk.spring;

import cn.tolim.brainid.platform.sdk.client.BrainIdOidcClient;
import cn.tolim.brainid.platform.sdk.client.BrainIdOidcOperations;
import cn.tolim.brainid.platform.sdk.client.BrainIdPdpClient;
import cn.tolim.brainid.platform.sdk.client.BrainIdPdpOperations;
import cn.tolim.brainid.platform.sdk.manifest.BrainIdManifestLoader;
import cn.tolim.brainid.platform.sdk.manifest.BrainIdManifestServlet;
import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcConfiguration;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdDataRequestResolver;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdPermissionResolver;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdPermissionRules;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdSsoConfiguration;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdSsoFilter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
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
            BrainIdPlatformProperties properties, BrainIdManifest manifest) {
        String discoveryUri = requireText(
                properties.discoveryUri(), "brainid.platform.discovery-uri");
        String clientId = properties.clientId() == null
                || properties.clientId().isBlank()
                ? manifest.appId()
                : properties.clientId();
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
    BrainIdPdpOperations brainIdPdpOperations(
            BrainIdPlatformProperties properties) {
        String pdpBaseUrl = requireText(
                properties.pdpBaseUrl(), "brainid.platform.pdp-base-url");
        return BrainIdPdpClient.builder(pdpBaseUrl).build();
    }

    @Bean
    @ConditionalOnMissingBean
    BrainIdManifest brainIdManifest(BrainIdPlatformProperties properties) {
        return new BrainIdManifestLoader().fromClasspath(
                properties.manifestLocation());
    }

    @Bean
    @ConditionalOnMissingBean
    ServletRegistrationBean<BrainIdManifestServlet> brainIdManifestServlet(
            BrainIdManifest manifest, BrainIdPlatformProperties properties) {
        ServletRegistrationBean<BrainIdManifestServlet> registration =
                new ServletRegistrationBean<>(
                        new BrainIdManifestServlet(manifest),
                        properties.manifestPath());
        registration.setLoadOnStartup(1);
        return registration;
    }

    @Bean
    @ConditionalOnMissingBean
    BrainIdSsoConfiguration brainIdSsoConfiguration(
            BrainIdPlatformProperties properties,
            BrainIdOidcOperations oidc,
            BrainIdPdpOperations pdp,
            ObjectProvider<BrainIdDataRequestResolver> dataRequestResolver) {
        String redirectUri = requireText(
                properties.redirectUri(), "brainid.platform.redirect-uri");
        BrainIdSsoConfiguration.Builder builder = BrainIdSsoConfiguration
                .builder(oidc, pdp)
                .redirectUri(URI.create(redirectUri))
                .scopes(properties.scopes())
                .excludedPaths(properties.excludedPaths())
                .denyUnmappedPermissions(properties.denyUnmappedPermissions());
        if (properties.postLogoutRedirectUri() != null
                && !properties.postLogoutRedirectUri().isBlank()) {
            builder.postLogoutRedirectUri(
                    URI.create(properties.postLogoutRedirectUri()));
        }
        BrainIdPermissionResolver permissionResolver = permissionResolver(properties);
        if (permissionResolver != null) {
            builder.permissionResolver(permissionResolver);
        }
        BrainIdDataRequestResolver resolver = dataRequestResolver.getIfAvailable();
        if (resolver != null) {
            builder.dataRequestResolver(resolver);
        }
        return builder.build();
    }

    @Bean
    @ConditionalOnMissingBean(name = "brainIdSsoFilterRegistration")
    FilterRegistrationBean<BrainIdSsoFilter> brainIdSsoFilterRegistration(
            BrainIdSsoConfiguration configuration) {
        FilterRegistrationBean<BrainIdSsoFilter> registration =
                new FilterRegistrationBean<>(new BrainIdSsoFilter(configuration));
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }

    private static BrainIdPermissionResolver permissionResolver(
            BrainIdPlatformProperties properties) {
        if (properties.permissionRules().isEmpty()) {
            return null;
        }
        BrainIdPermissionRules.Builder builder = BrainIdPermissionRules.builder();
        for (BrainIdPlatformProperties.PermissionRule rule : properties.permissionRules()) {
            builder.rule(rule.method(), rule.path(), rule.permission());
        }
        return builder.build();
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required");
        }
        return value;
    }
}
