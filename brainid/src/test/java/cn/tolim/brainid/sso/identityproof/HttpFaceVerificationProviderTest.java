package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfig;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigService;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigStore;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderSecretCipher;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderType;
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

import java.nio.charset.StandardCharsets;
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
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HttpFaceVerificationProviderTest {

    private static final String ENDPOINT = "https://face.example.test/verify";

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
    void mapsAProviderMatch() {
        server.expect(requestTo(ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer secret-key"))
                .andExpect(content().json("""
                        {"username":"alice","image":"YWxpY2U="}
                        """))
                .andRespond(withSuccess("""
                        {"matched":true,"score":0.93,"subject":"alice","message":"ok"}
                        """, MediaType.APPLICATION_JSON));

        FaceResult result = provider().verify(new FaceVerificationRequest("alice",
                "alice".getBytes(StandardCharsets.UTF_8)));

        assertThat(result.matched()).isTrue();
        assertThat(result.score()).isEqualTo(0.93d);
        assertThat(result.subject()).isEqualTo("alice");
        assertThat(result.message()).isEqualTo("ok");
        server.verify();
    }

    @Test
    void translatesAProviderServerFailureIntoAConflict() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(withServerError());

        assertThatThrownBy(() -> provider().verify(
                new FaceVerificationRequest("alice", new byte[]{1})))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("FACE_PROVIDER_UNAVAILABLE"));
        server.verify();
    }

    @Test
    void rejectsAVerificationWithoutAConfiguredEndpoint() {
        HttpFaceVerificationProvider unconfigured = new HttpFaceVerificationProvider(
                timeout -> builder.build(), "", "", 5, configService());

        assertThatThrownBy(() -> unconfigured.verify(
                new FaceVerificationRequest("alice", new byte[]{1})))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("FACE_PROVIDER_NOT_CONFIGURED"));
    }

    @Test
    void prefersTheStoredConfigurationOfTheCurrentInstitution() {
        bindCurrentInst("inst-1");
        when(store.find("inst-1", IdentityProviderType.FACE))
                .thenReturn(Optional.of(config(1, "https://face.db.test/verify", "db-key")));
        server.expect(requestTo("https://face.db.test/verify"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer db-key"))
                .andRespond(withSuccess("""
                        {"matched":true,"score":0.88,"subject":"alice","message":"from db"}
                        """, MediaType.APPLICATION_JSON));

        FaceResult result = provider().verify(new FaceVerificationRequest("alice",
                "alice".getBytes(StandardCharsets.UTF_8)));

        assertThat(result.matched()).isTrue();
        assertThat(result.message()).isEqualTo("from db");
        server.verify();
    }

    @Test
    void ignoresAnInactiveStoredConfiguration() {
        bindCurrentInst("inst-1");
        when(store.find("inst-1", IdentityProviderType.FACE))
                .thenReturn(Optional.of(config(2, "https://face.db.test/verify", "db-key")));
        server.expect(requestTo(ENDPOINT))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer secret-key"))
                .andRespond(withSuccess("""
                        {"matched":true,"score":0.5,"subject":"alice","message":"from properties"}
                        """, MediaType.APPLICATION_JSON));

        FaceResult result = provider().verify(new FaceVerificationRequest("alice",
                "alice".getBytes(StandardCharsets.UTF_8)));

        assertThat(result.message()).isEqualTo("from properties");
        server.verify();
    }

    private HttpFaceVerificationProvider provider() {
        return new HttpFaceVerificationProvider(timeout -> builder.build(), ENDPOINT,
                "secret-key", 5, configService());
    }

    private IdentityProviderConfigService configService() {
        return new IdentityProviderConfigService(store);
    }

    private static IdentityProviderConfig config(int status, String endpoint, String apiKey) {
        return new IdentityProviderConfig("config-1", "inst-1", IdentityProviderType.FACE,
                endpoint, IdentityProviderSecretCipher.encrypt(apiKey), 9, status, "admin",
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