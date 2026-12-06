package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RestClientFederationOidcClientTest {

    private MockRestServiceServer server;

    private RestClientFederationOidcClient client;

    private FederationOidcIdp idp;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new RestClientFederationOidcClient(builder);
        idp = new FederationOidcIdp("idp-1", "inst-1", "https://idp.example.test", "client-1",
                "client-secret", "openid profile email",
                "https://idp.example.test/authorize", "https://idp.example.test/token",
                "https://idp.example.test/userinfo", "https://idp.example.test/jwks", null,
                true);
    }

    @Test
    void exchangesTheAuthorizationCodeWithClientSecretPost() {
        server.expect(requestTo("https://idp.example.test/token"))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().formDataContains(Map.of(
                        "grant_type", "authorization_code",
                        "code", "code-1",
                        "redirect_uri", "https://brainid.example.test/callback",
                        "client_id", "client-1",
                        "client_secret", "client-secret")))
                .andRespond(withSuccess("""
                        {
                          "access_token": "access-1",
                          "id_token": "id-token-1",
                          "token_type": "Bearer"
                        }
                        """, MediaType.APPLICATION_JSON));

        FederationOidcClient.TokenResponse response =
                client.exchangeCode(idp, "code-1", "https://brainid.example.test/callback");

        assertThat(response.accessToken()).isEqualTo("access-1");
        assertThat(response.idToken()).isEqualTo("id-token-1");
        server.verify();
    }

    @Test
    void rejectsARejectedAuthorizationCode() {
        server.expect(requestTo("https://idp.example.test/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> client.exchangeCode(idp, "code-1",
                "https://brainid.example.test/callback"))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_TOKEN_EXCHANGE_FAILED"));
    }

    @Test
    void rejectsATokenResponseWithoutAnIdentityToken() {
        server.expect(requestTo("https://idp.example.test/token"))
                .andRespond(withSuccess("{\"access_token\":\"access-1\"}",
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.exchangeCode(idp, "code-1",
                "https://brainid.example.test/callback"))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode())
                                .isEqualTo("OIDC_UPSTREAM_INVALID_RESPONSE"));
    }

    @Test
    void readsTheUserProfileWithTheAccessToken() {
        server.expect(requestTo("https://idp.example.test/userinfo"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-1"))
                .andRespond(withSuccess("""
                        {"sub":"subject-1","email":"alice@example.test"}
                        """, MediaType.APPLICATION_JSON));

        Map<String, Object> profile = client.fetchUserInfo(idp, "access-1");

        assertThat(profile).containsEntry("sub", "subject-1")
                .containsEntry("email", "alice@example.test");
    }

    @Test
    void reportsAnUnavailableUserProfile() {
        server.expect(requestTo("https://idp.example.test/userinfo"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> client.fetchUserInfo(idp, "access-1"))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_UPSTREAM_UNAVAILABLE"));
    }

    @Test
    void loadsTheKeySetDocument() {
        server.expect(requestTo("https://idp.example.test/jwks"))
                .andRespond(withSuccess("{\"keys\":[{\"kty\":\"RSA\"}]}",
                        MediaType.APPLICATION_JSON));

        String jwks = client.fetchJwks("https://idp.example.test/jwks");

        assertThat(jwks).contains("\"keys\"");
    }

    @Test
    void rejectsAnEmptyKeySetDocument() {
        server.expect(requestTo("https://idp.example.test/jwks"))
                .andRespond(withSuccess("", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.fetchJwks("https://idp.example.test/jwks"))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode())
                                .isEqualTo("OIDC_UPSTREAM_INVALID_RESPONSE"));
    }
}