package cn.tolim.brainid.communal.data.syncclient;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScimEndpointGuardTest {

    private static final List<String> BLOCKED_ENDPOINTS = List.of(
            "http://127.0.0.1/scim",
            "http://[::1]/scim",
            "http://10.1.2.3/scim",
            "http://172.16.0.9/scim",
            "http://192.168.10.4/scim",
            "http://169.254.10.20/scim",
            "http://100.64.0.1/scim",
            "http://198.18.0.10/scim",
            "http://224.0.0.1/scim",
            "http://[fd12::1]/scim");

    private final ScimEndpointGuard guard = new ScimEndpointGuard(false);

    @Test
    void acceptsPublicAddressAndNormalizesTrailingSlash() {
        URI endpoint = guard.requireAllowed("https://203.0.113.10/scim/v2/");

        assertThat(endpoint.toString()).isEqualTo("https://203.0.113.10/scim/v2");
    }

    @Test
    void rejectsLoopbackPrivateAndLinkLocalAddresses() {
        for (String endpoint : BLOCKED_ENDPOINTS) {
            assertThatThrownBy(() -> guard.requireAllowed(endpoint))
                    .as(endpoint)
                    .isInstanceOf(ValidationException.class)
                    .hasMessageContaining("loopback, private, link-local or reserved");
        }
    }

    @Test
    void rejectsNonHttpScheme() {
        assertThatThrownBy(() -> guard.requireAllowed("ftp://203.0.113.10/scim"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("must use http or https");
    }

    @Test
    void rejectsCredentialsQueryAndFragment() {
        assertThatThrownBy(() -> guard.requireAllowed("https://user:secret@203.0.113.10/scim"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("must not contain credentials");
        assertThatThrownBy(() -> guard.requireAllowed("https://203.0.113.10/scim?filter=x"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("must not contain credentials");
        assertThatThrownBy(() -> guard.requireAllowed("https://203.0.113.10/scim#part"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("must not contain credentials");
    }

    @Test
    void rejectsMissingHostAndBlankEndpoint() {
        assertThatThrownBy(() -> guard.requireAllowed("https:///scim"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("must name a host");
        assertThatThrownBy(() -> guard.requireAllowed("  "))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("SCIM endpoint is required");
    }

    @Test
    void allowsPrivateAddressesWhenConfigured() {
        ScimEndpointGuard permissive = new ScimEndpointGuard(true);

        URI endpoint = permissive.requireAllowed("http://127.0.0.1:8080/scim");

        assertThat(endpoint.toString()).isEqualTo("http://127.0.0.1:8080/scim");
    }
}