package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfig;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigService;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigStore;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderSecretCipher;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderType;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStatus;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HttpIdentityVerificationProviderTest {

    private static final String ENDPOINT = "https://idv.example.test/v1/verifications/";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final IdentityProviderConfigStore store = mock(IdentityProviderConfigStore.class);

    @BeforeAll
    static void configureReciprocalKey() {
        PasswordReciprocal.setReciprocalKey("0123456789abcdef0123456789abcdef");
    }

    @BeforeEach
    void defaultToNoStoredConfiguration() {
        when(store.find(any(), any())).thenReturn(Optional.empty());
    }

    @AfterEach
    void clearRequestAttributes() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void startMapsAProviderSessionToAPendingResult() {
        server.expect(requestTo("https://idv.example.test/v1/verifications/start"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"instId":"inst-1","userId":"user-1","username":"alice"}
                        """))
                .andRespond(withSuccess("""
                        {"reference":"idv-1","status":"pending","message":"started"}
                        """, MediaType.APPLICATION_JSON));

        IdvResult result = provider().start(new IdvStartRequest("inst-1", "user-1", "alice"));

        assertThat(result.reference()).isEqualTo("idv-1");
        assertThat(result.status()).isEqualTo(IdentityVerificationStatus.PENDING);
        assertThat(result.message()).isEqualTo("started");
        server.verify();
    }

    @Test
    void startPrefersTheStoredConfigurationOfTheRequestInstitution() {
        when(store.find("inst-1", IdentityProviderType.IDV))
                .thenReturn(Optional.of(config("inst-1", "https://idv.db.test/v2/", "db-key")));
        server.expect(requestTo("https://idv.db.test/v2/start"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer db-key"))
                .andRespond(withSuccess("""
                        {"reference":"idv-9","status":"pending","message":"from db"}
                        """, MediaType.APPLICATION_JSON));

        IdvResult result = provider().start(new IdvStartRequest("inst-1", "user-1", "alice"));

        assertThat(result.reference()).isEqualTo("idv-9");
        assertThat(result.message()).isEqualTo("from db");
        server.verify();
    }

    @Test
    void completeUsesTheStoredConfigurationOfTheCurrentInstitution() {
        bindCurrentInst("inst-2");
        when(store.find("inst-2", IdentityProviderType.IDV))
                .thenReturn(Optional.of(config("inst-2", "https://idv.db.test/v2/", "db-key")));
        server.expect(requestTo("https://idv.db.test/v2/complete"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer db-key"))
                .andExpect(content().json("""
                        {"reference":"idv-1"}
                        """))
                .andRespond(withSuccess("""
                        {"reference":"idv-1","status":"verified","message":"done"}
                        """, MediaType.APPLICATION_JSON));

        IdvResult result = provider().complete(new IdvCompleteRequest("idv-1"));

        assertThat(result.status()).isEqualTo(IdentityVerificationStatus.VERIFIED);
        assertThat(result.message()).isEqualTo("done");
        server.verify();
    }

    @Test
    void completeRejectsAnUnknownProviderStatus() {
        server.expect(requestTo("https://idv.example.test/v1/verifications/complete"))
                .andRespond(withSuccess("""
                        {"reference":"idv-1","status":"approved"}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider().complete(new IdvCompleteRequest("idv-1")))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("IDV_PROVIDER_RESPONSE_INVALID"));
        server.verify();
    }

    @Test
    void startRejectsAProviderSessionWithoutAReference() {
        server.expect(requestTo("https://idv.example.test/v1/verifications/start"))
                .andRespond(withSuccess("""
                        {"status":"pending"}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider().start(new IdvStartRequest("inst-1", "user-1", "alice")))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("IDV_PROVIDER_RESPONSE_INVALID"));
    }

    private HttpIdentityVerificationProvider provider() {
        return new HttpIdentityVerificationProvider(timeout -> builder.build(), ENDPOINT, "", 5,
                new IdentityProviderConfigService(store));
    }

    private static IdentityProviderConfig config(String instId, String endpoint, String apiKey) {
        return new IdentityProviderConfig("config-1", instId, IdentityProviderType.IDV,
                endpoint, IdentityProviderSecretCipher.encrypt(apiKey), 9, 1, "admin",
                Instant.parse("2026-06-01T00:00:00Z"), "admin",
                Instant.parse("2026-06-01T00:00:00Z"));
    }

    private static void bindCurrentInst(String instId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        Institutions institutions = new Institutions();
        institutions.setId(instId);
        request.getSession().setAttribute(WebConstants.CURRENT_INST, institutions);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}