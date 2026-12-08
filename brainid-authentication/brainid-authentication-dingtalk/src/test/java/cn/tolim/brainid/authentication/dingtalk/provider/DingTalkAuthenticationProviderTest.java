package cn.tolim.brainid.authentication.dingtalk.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationRequest;
import cn.tolim.brainid.authentication.core.error.AuthenticationProviderException;
import cn.tolim.brainid.authentication.dingtalk.config.DingTalkAuthenticationProperties;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkAuthenticationRejectedException;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkErrorCodes;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkIdentityMissingException;
import cn.tolim.brainid.authentication.dingtalk.model.DingTalkUser;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import org.junit.jupiter.api.Test;

class DingTalkAuthenticationProviderTest {

    private static final String AUTHORIZATION_ENDPOINT = "https://login.dingtalk.com/oauth2/auth";
    private static final Duration STATE_TTL = Duration.ofMinutes(10);
    private static final DingTalkAuthenticationProperties PROPERTIES = new DingTalkAuthenticationProperties(
            "test-client-id", "test-client-secret", AUTHORIZATION_ENDPOINT, "openid", "", STATE_TTL);
    private static final String STATE = "state-1";
    private static final String REDIRECT_URI = "https://sso.example.com/callback?tenant=t1";
    private static final String AUTHORIZATION_CODE = "test-authorization-code";
    private static final String USER_ACCESS_TOKEN = "test-user-access-token";

    private final FakeOAuthClient oauthClient = new FakeOAuthClient();
    private final DingTalkAuthenticationProvider provider =
            new DingTalkAuthenticationProvider(PROPERTIES, oauthClient);

    @Test
    void identifiesProviderAsDingtalk() {
        assertThat(provider.provider()).isEqualTo("dingtalk");
    }

    @Test
    void buildsAuthorizationUrlWithDocumentedParameters() {
        String url = provider.authorizationUrl(STATE, REDIRECT_URI);

        assertThat(url).startsWith(AUTHORIZATION_ENDPOINT + "?");
        assertThat(url).contains("redirect_uri=https%3A%2F%2Fsso.example.com%2Fcallback%3Ftenant%3Dt1");
        assertThat(queryParameters(url)).containsExactlyInAnyOrderEntriesOf(Map.of(
                "redirect_uri", REDIRECT_URI,
                "response_type", "code",
                "client_id", "test-client-id",
                "scope", "openid",
                "state", STATE,
                "prompt", "consent"));
    }

    @Test
    void addsCorpIdAndWidensScopeWhenACorpIdIsConfigured() {
        DingTalkAuthenticationProperties properties = new DingTalkAuthenticationProperties(
                "test-client-id", "test-client-secret", AUTHORIZATION_ENDPOINT, "openid", "ding-corp", STATE_TTL);
        DingTalkAuthenticationProvider providerWithCorp =
                new DingTalkAuthenticationProvider(properties, oauthClient);

        Map<String, String> parameters =
                queryParameters(providerWithCorp.authorizationUrl(STATE, REDIRECT_URI));

        assertThat(parameters).containsEntry("scope", "openid corpid");
        assertThat(parameters).containsEntry("corpId", "ding-corp");
    }

    @Test
    void keepsAnAlreadyConfiguredCorpIdScope() {
        DingTalkAuthenticationProperties properties = new DingTalkAuthenticationProperties(
                "test-client-id", "test-client-secret", AUTHORIZATION_ENDPOINT, "openid corpid", "ding-corp", STATE_TTL);
        DingTalkAuthenticationProvider providerWithCorp =
                new DingTalkAuthenticationProvider(properties, oauthClient);

        assertThat(queryParameters(providerWithCorp.authorizationUrl(STATE, REDIRECT_URI)))
                .containsEntry("scope", "openid corpid");
    }

    @Test
    void rejectsBlankState() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> provider.authorizationUrl(" ", REDIRECT_URI))
                .withMessage("state must not be blank");
    }

    @Test
    void rejectsBlankRedirectUri() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> provider.authorizationUrl(STATE, null))
                .withMessage("redirectUri must not be blank");
    }

    @Test
    void authenticatesByUnionId() {
        oauthClient.user = new DingTalkUser("open-1", "union-1", "Tester");

        ExternalIdentity identity = provider.authenticate(new ExternalAuthenticationRequest(AUTHORIZATION_CODE, REDIRECT_URI));

        assertThat(identity).isEqualTo(new ExternalIdentity("dingtalk", "union-1"));
        assertThat(oauthClient.requestedCode).isEqualTo(AUTHORIZATION_CODE);
        assertThat(oauthClient.requestedToken).isEqualTo(USER_ACCESS_TOKEN);
    }

    @Test
    void fallsBackToOpenIdWhenUnionIdIsBlank() {
        oauthClient.user = new DingTalkUser("open-1", " ", "Tester");

        ExternalIdentity identity = provider.authenticate(new ExternalAuthenticationRequest(AUTHORIZATION_CODE, REDIRECT_URI));

        assertThat(identity).isEqualTo(new ExternalIdentity("dingtalk", "open-1"));
    }

    @Test
    void failsWithAStableCodeWhenTheUserHasNoExternalId() {
        oauthClient.user = new DingTalkUser(" ", null, "Tester");

        assertThatExceptionOfType(DingTalkIdentityMissingException.class)
                .isThrownBy(() -> provider.authenticate(new ExternalAuthenticationRequest(AUTHORIZATION_CODE, REDIRECT_URI)))
                .withMessage("dingtalk user response did not contain a user identifier")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(DingTalkErrorCodes.DINGTALK_IDENTITY_MISSING));
    }

    @Test
    void propagatesTokenExchangeRejection() {
        DingTalkAuthenticationRejectedException rejection = new DingTalkAuthenticationRejectedException();
        oauthClient.tokenFailure = rejection;

        assertThatExceptionOfType(DingTalkAuthenticationRejectedException.class)
                .isThrownBy(() -> provider.authenticate(new ExternalAuthenticationRequest(AUTHORIZATION_CODE, REDIRECT_URI)))
                .isSameAs(rejection);
    }

    @Test
    void propagatesUserLookupRejection() {
        DingTalkAuthenticationRejectedException rejection = new DingTalkAuthenticationRejectedException();
        oauthClient.userFailure = rejection;

        assertThatExceptionOfType(DingTalkAuthenticationRejectedException.class)
                .isThrownBy(() -> provider.authenticate(new ExternalAuthenticationRequest(AUTHORIZATION_CODE, REDIRECT_URI)))
                .isSameAs(rejection);
    }

    @Test
    void wrapsUnexpectedTokenExchangeFailure() {
        IllegalStateException failure = new IllegalStateException("connection reset");
        oauthClient.tokenFailure = failure;

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> provider.authenticate(new ExternalAuthenticationRequest(AUTHORIZATION_CODE, REDIRECT_URI)))
                .withMessage("authentication provider failed: dingtalk")
                .withCause(failure)
                .withMessageNotContaining(AUTHORIZATION_CODE);
    }

    @Test
    void wrapsUnexpectedUserLookupFailure() {
        IllegalStateException failure = new IllegalStateException("connection reset");
        oauthClient.userFailure = failure;

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> provider.authenticate(new ExternalAuthenticationRequest(AUTHORIZATION_CODE, REDIRECT_URI)))
                .withMessage("authentication provider failed: dingtalk")
                .withCause(failure)
                .withMessageNotContaining(USER_ACCESS_TOKEN);
    }

    private static Map<String, String> queryParameters(String url) {
        return Arrays.stream(URI.create(url).getRawQuery().split("&"))
                .map(parameter -> parameter.split("=", 2))
                .collect(Collectors.toMap(
                        parameter -> URLDecoder.decode(parameter[0], StandardCharsets.UTF_8),
                        parameter -> URLDecoder.decode(parameter[1], StandardCharsets.UTF_8)));
    }

    private static final class FakeOAuthClient implements DingTalkOAuthClient {

        private DingTalkUser user;
        private RuntimeException tokenFailure;
        private RuntimeException userFailure;
        private String requestedCode;
        private String requestedToken;

        @Override
        public String userAccessToken(String code) {
            requestedCode = code;
            if (tokenFailure != null) {
                throw tokenFailure;
            }
            return USER_ACCESS_TOKEN;
        }

        @Override
        public DingTalkUser user(String userAccessToken) {
            requestedToken = userAccessToken;
            if (userFailure != null) {
                throw userFailure;
            }
            return user;
        }
    }
}