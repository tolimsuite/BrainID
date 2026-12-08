package cn.tolim.brainid.protocol.oauth2.metadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.oauth2.support.AbstractProtocolIntegrationTest;
import org.junit.jupiter.api.Test;

class ProviderMetadataIntegrationTest extends AbstractProtocolIntegrationTest {

    private static final String ISSUER = "https://sso.example.com";

    @Test
    void publishesTheOpenidProviderConfigurationUnderTheVersionedPrefix() throws Exception {
        Map<String, Object> metadata = json(mockMvc.perform(get("/.well-known/openid-configuration"))
                .andExpect(status().isOk())
                .andReturn());

        assertThat(metadata).containsEntry("issuer", ISSUER);
        assertThat(metadata).containsEntry("authorization_endpoint", ISSUER + ApiVersion.path("oauth2/authorize"));
        assertThat(metadata).containsEntry("token_endpoint", ISSUER + ApiVersion.path("oauth2/token"));
        assertThat(metadata).containsEntry("jwks_uri", ISSUER + ApiVersion.path("oauth2/jwks"));
        assertThat(metadata).containsEntry("userinfo_endpoint", ISSUER + ApiVersion.path("oidc/userinfo"));
        assertThat(metadata).containsEntry("end_session_endpoint", ISSUER + ApiVersion.path("oidc/logout"));
        assertThat(metadata).containsEntry("device_authorization_endpoint",
                ISSUER + ApiVersion.path("oauth2/device_authorization"));
        assertThat(metadata).containsEntry("pushed_authorization_request_endpoint", ISSUER + ApiVersion.path("oauth2/par"));
        assertThat(metadata).containsEntry("token_endpoint_auth_methods_supported",
                List.of("client_secret_basic", "client_secret_post", "none"));
        assertThat(metadata).containsEntry("code_challenge_methods_supported", List.of("S256"));
        assertThat(metadata.get("grant_types_supported").toString())
                .contains("authorization_code", "refresh_token", "client_credentials",
                        "urn:ietf:params:oauth:grant-type:device_code")
                .doesNotContain("token-exchange");
        assertThat(metadata).doesNotContainKey("registration_endpoint");
        assertThat(metadata).doesNotContainKey("tls_client_certificate_bound_access_tokens");
    }

    @Test
    void publishesTheOAuth2AuthorizationServerMetadataUnderTheVersionedPrefix() throws Exception {
        Map<String, Object> metadata = json(mockMvc.perform(get("/.well-known/oauth-authorization-server"))
                .andExpect(status().isOk())
                .andReturn());

        assertThat(metadata).containsEntry("issuer", ISSUER);
        assertThat(metadata).containsEntry("authorization_endpoint", ISSUER + ApiVersion.path("oauth2/authorize"));
        assertThat(metadata).containsEntry("token_endpoint", ISSUER + ApiVersion.path("oauth2/token"));
        assertThat(metadata).containsEntry("revocation_endpoint", ISSUER + ApiVersion.path("oauth2/revoke"));
        assertThat(metadata).containsEntry("introspection_endpoint", ISSUER + ApiVersion.path("oauth2/introspect"));
        assertThat(metadata).containsEntry("token_endpoint_auth_methods_supported",
                List.of("client_secret_basic", "client_secret_post", "none"));
        assertThat(metadata).containsEntry("revocation_endpoint_auth_methods_supported",
                List.of("client_secret_basic", "client_secret_post"));
        assertThat(metadata).containsEntry("introspection_endpoint_auth_methods_supported",
                List.of("client_secret_basic", "client_secret_post"));
        assertThat(metadata).containsEntry("code_challenge_methods_supported", List.of("S256"));
        assertThat(metadata).containsEntry("response_types_supported", List.of("code"));
    }
}