package cn.tolim.brainid.protocol.oauth2.config;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import cn.tolim.brainid.protocol.oauth2.oidc.OidcProviderMetadataCustomizer;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationServerMetadata;
import org.springframework.security.oauth2.server.authorization.oidc.OidcProviderConfiguration;

public final class CapabilityMetadataCustomizer
        implements OAuth2ServerMetadataCustomizer, OidcProviderMetadataCustomizer {

    private static final String TLS_BOUND_CLAIM = "tls_client_certificate_bound_access_tokens";

    // only grants whose client registrations this server maps are advertised
    private static final List<String> GRANT_TYPES = List.of(
            AuthorizationGrantType.AUTHORIZATION_CODE.getValue(),
            AuthorizationGrantType.REFRESH_TOKEN.getValue(),
            AuthorizationGrantType.CLIENT_CREDENTIALS.getValue(),
            AuthorizationGrantType.DEVICE_CODE.getValue());

    private static final Consumer<List<String>> SUPPORTED_GRANT_TYPES = grantTypes -> {
        grantTypes.clear();
        grantTypes.addAll(GRANT_TYPES);
    };

    // no endpoint accepts a mutual-TLS bound certificate, so the claim must not be advertised
    private static final Consumer<Map<String, Object>> DROP_TLS_BOUND_CLAIM =
            claims -> claims.remove(TLS_BOUND_CLAIM);

    @Override
    public void customize(OAuth2AuthorizationServerMetadata.Builder builder) {
        builder.grantTypes(SUPPORTED_GRANT_TYPES).claims(DROP_TLS_BOUND_CLAIM);
    }

    @Override
    public void customize(OidcProviderConfiguration.Builder builder) {
        builder.grantTypes(SUPPORTED_GRANT_TYPES).claims(DROP_TLS_BOUND_CLAIM);
    }
}