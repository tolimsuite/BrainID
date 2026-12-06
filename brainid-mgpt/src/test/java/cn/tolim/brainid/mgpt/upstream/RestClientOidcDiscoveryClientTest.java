package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RestClientOidcDiscoveryClientTest {

    private MockRestServiceServer server;

    private RestClientOidcDiscoveryClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new RestClientOidcDiscoveryClient(builder);
    }

    @Test
    void readsTheWellKnownDocument() {
        server.expect(requestTo("https://idp.example.test/.well-known/openid-configuration"))
                .andRespond(withSuccess("""
                        {
                          "issuer": "https://idp.example.test",
                          "authorization_endpoint": "https://idp.example.test/authorize",
                          "token_endpoint": "https://idp.example.test/token",
                          "userinfo_endpoint": "https://idp.example.test/userinfo",
                          "jwks_uri": "https://idp.example.test/jwks"
                        }
                        """, MediaType.APPLICATION_JSON));

        OidcDiscoveryClient.OidcDiscoveryDocument document =
                client.discover("https://idp.example.test/");

        assertThat(document.authorizationEndpoint())
                .isEqualTo("https://idp.example.test/authorize");
        assertThat(document.tokenEndpoint()).isEqualTo("https://idp.example.test/token");
        assertThat(document.userinfoEndpoint()).isEqualTo("https://idp.example.test/userinfo");
        assertThat(document.jwksUri()).isEqualTo("https://idp.example.test/jwks");
        server.verify();
    }

    @Test
    void rejectsADocumentWithoutRequiredEndpoints() {
        server.expect(requestTo("https://idp.example.test/.well-known/openid-configuration"))
                .andRespond(withSuccess("{\"issuer\":\"https://idp.example.test\"}",
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.discover("https://idp.example.test"))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_DISCOVERY_FAILED"));
    }

    @Test
    void reportsAnUnreachableDiscoveryDocument() {
        server.expect(requestTo("https://idp.example.test/.well-known/openid-configuration"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.discover("https://idp.example.test"))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_DISCOVERY_FAILED"));
    }
}