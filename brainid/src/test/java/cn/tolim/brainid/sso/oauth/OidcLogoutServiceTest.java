package cn.tolim.brainid.sso.oauth;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.NoSuchClientException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OidcLogoutServiceTest {

    private static final String AUTHZ_URI = "https://sso.example";

    private static final String CLIENT_ID = "client-1";

    private ClientDetailsService clientDetailsService;

    private OidcLogoutService service;

    @BeforeEach
    void setUp() {
        clientDetailsService = mock(ClientDetailsService.class);
        ApplicationConfig config = new ApplicationConfig();
        config.setAuthzUri(AUTHZ_URI);
        service = new OidcLogoutService(clientDetailsService, config);
    }

    @Test
    void postLogoutRedirectWithoutIdTokenHintIsRejected() {
        assertThatThrownBy(() -> service.redirectTarget(null, "https://rp.example/logged-out",
                "state-1"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("requires an id_token_hint")
                .hasFieldOrPropertyWithValue("code", "LOGOUT_HINT_INVALID");
    }

    @Test
    void missingHintWithoutRedirectReturnsTheLoginPage() {
        String target = service.redirectTarget("  ", null, null);

        assertThat(target).isEqualTo(AUTHZ_URI + ApiVersion.PREFIX + "/sign/login/get");
    }

    @Test
    void hintThatIsNotASignedJwtIsRejected() {
        assertThatThrownBy(() -> service.redirectTarget("not-a-jwt", null, null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not a signed JWT")
                .hasFieldOrPropertyWithValue("code", "LOGOUT_HINT_INVALID");
    }

    @Test
    void hintWithoutAnAudienceIsRejected() {
        String hint = token(null, AUTHZ_URI);

        assertThatThrownBy(() -> service.redirectTarget(hint, null, null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("no audience")
                .hasFieldOrPropertyWithValue("code", "LOGOUT_HINT_INVALID");
    }

    @Test
    void hintForAnUnknownClientIsRejected() {
        when(clientDetailsService.loadClientByClientId(CLIENT_ID, true))
                .thenThrow(new NoSuchClientException("No client with requested id: " + CLIENT_ID));
        String hint = token(CLIENT_ID, AUTHZ_URI);

        assertThatThrownBy(() -> service.redirectTarget(hint, null, null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("unknown client")
                .hasFieldOrPropertyWithValue("code", "LOGOUT_HINT_INVALID");
    }

    @Test
    void hintIssuedByAnotherProviderIsRejected() {
        BaseClientDetails client = new BaseClientDetails();
        client.setClientId(CLIENT_ID);
        client.setIssuer("https://other.example");
        client.setPostLogoutRedirectUris(Set.of("https://rp.example/logged-out"));
        when(clientDetailsService.loadClientByClientId(CLIENT_ID, true)).thenReturn(client);
        String hint = token(CLIENT_ID, AUTHZ_URI);

        assertThatThrownBy(() -> service.redirectTarget(hint, "https://rp.example/logged-out", null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("another provider")
                .hasFieldOrPropertyWithValue("code", "LOGOUT_HINT_INVALID");
    }

    private static String token(String audience, String issuer) {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().issuer(issuer);
        if (audience != null) {
            claims.audience(audience);
        }
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.HS256).build();
        return header.toBase64URL() + "." + claims.build().toPayload().toBase64URL() + "."
                + Base64URL.encode(new byte[]{1, 2, 3});
    }
}