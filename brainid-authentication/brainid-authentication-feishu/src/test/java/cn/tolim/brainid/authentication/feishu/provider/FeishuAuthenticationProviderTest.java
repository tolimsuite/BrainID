package cn.tolim.brainid.authentication.feishu.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationRequest;
import cn.tolim.brainid.authentication.core.error.AuthenticationProviderException;
import cn.tolim.brainid.authentication.feishu.config.FeishuAuthenticationProperties;
import cn.tolim.brainid.authentication.feishu.error.FeishuAuthenticationRejectedException;
import cn.tolim.brainid.authentication.feishu.error.FeishuErrorCodes;
import cn.tolim.brainid.authentication.feishu.error.FeishuIdentityMissingException;
import cn.tolim.brainid.authentication.feishu.model.FeishuUser;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import org.junit.jupiter.api.Test;

class FeishuAuthenticationProviderTest {

    private static final String DEFAULT_ENDPOINT = FeishuAuthenticationProperties.DEFAULT_AUTHORIZATION_ENDPOINT;
    private static final Duration STATE_TTL = Duration.ofMinutes(10);
    private static final FeishuAuthenticationProperties PROPERTIES =
            new FeishuAuthenticationProperties("cli_test_app", "test-secret", DEFAULT_ENDPOINT, "", STATE_TTL);
    private static final ExternalAuthenticationRequest REQUEST =
            new ExternalAuthenticationRequest("auth-code", "https://sso.example.com/callback");

    @Test
    void reportsFeishuProviderName() {
        FeishuAuthenticationProvider provider = providerWithUser("ou_open", "on_union");

        assertThat(provider.provider()).isEqualTo("feishu");
    }

    @Test
    void buildsAuthorizationUrlWithEncodedParameters() {
        FeishuAuthenticationProvider provider = providerWithUser("ou_open", "on_union");

        String url = provider.authorizationUrl("state-123", "https://sso.example.com/callback?tenant=acme");

        assertThat(url).isEqualTo(DEFAULT_ENDPOINT
                + "?client_id=cli_test_app"
                + "&response_type=code"
                + "&redirect_uri=https%3A%2F%2Fsso.example.com%2Fcallback%3Ftenant%3Dacme"
                + "&state=state-123");
    }

    @Test
    void addsTheConfiguredScope() {
        FeishuAuthenticationProperties properties = new FeishuAuthenticationProperties(
                "cli_test_app", "test-secret", DEFAULT_ENDPOINT, "contact:user.base:readonly", STATE_TTL);
        FeishuAuthenticationProvider provider = new FeishuAuthenticationProvider(
                properties, new RecordingFeishuOAuthClient(new FeishuUser("ou_open", "on_union", "Test User")));

        String url = provider.authorizationUrl("state-123", "https://sso.example.com/callback");

        assertThat(url).isEqualTo(DEFAULT_ENDPOINT
                + "?client_id=cli_test_app"
                + "&response_type=code"
                + "&redirect_uri=https%3A%2F%2Fsso.example.com%2Fcallback"
                + "&scope=contact%3Auser.base%3Areadonly"
                + "&state=state-123");
    }

    @Test
    void rejectsBlankState() {
        FeishuAuthenticationProvider provider = providerWithUser("ou_open", "on_union");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> provider.authorizationUrl(null, "https://sso.example.com/callback"))
                .withMessage("state must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> provider.authorizationUrl(" ", "https://sso.example.com/callback"))
                .withMessage("state must not be blank");
    }

    @Test
    void rejectsBlankRedirectUri() {
        FeishuAuthenticationProvider provider = providerWithUser("ou_open", "on_union");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> provider.authorizationUrl("state-123", null))
                .withMessage("redirectUri must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> provider.authorizationUrl("state-123", " "))
                .withMessage("redirectUri must not be blank");
    }

    @Test
    void authenticatesWithUnionId() {
        RecordingFeishuOAuthClient client =
                new RecordingFeishuOAuthClient(new FeishuUser("ou_open", "on_union", "Test User"));
        FeishuAuthenticationProvider provider = new FeishuAuthenticationProvider(PROPERTIES, client);

        ExternalIdentity identity = provider.authenticate(REQUEST);

        assertThat(identity).isEqualTo(new ExternalIdentity("feishu", "on_union"));
        assertThat(client.exchangedCode).isEqualTo("auth-code");
        assertThat(client.presentedToken).isEqualTo(RecordingFeishuOAuthClient.ISSUED_TOKEN);
    }

    @Test
    void fallsBackToOpenIdWhenUnionIdIsBlank() {
        FeishuAuthenticationProvider provider = providerWithUser("ou_open", " ");

        ExternalIdentity identity = provider.authenticate(REQUEST);

        assertThat(identity).isEqualTo(new ExternalIdentity("feishu", "ou_open"));
    }

    @Test
    void failsWithAStableCodeWhenNoExternalIdIsReturned() {
        FeishuAuthenticationProvider provider = providerWithUser(" ", null);

        assertThatExceptionOfType(FeishuIdentityMissingException.class)
                .isThrownBy(() -> provider.authenticate(REQUEST))
                .withMessage("feishu user response did not contain a user identifier")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(FeishuErrorCodes.FEISHU_IDENTITY_MISSING));
    }

    @Test
    void propagatesTokenExchangeRejection() {
        FeishuAuthenticationRejectedException rejection = new FeishuAuthenticationRejectedException();
        FeishuAuthenticationProvider provider = new FeishuAuthenticationProvider(
                PROPERTIES, new RecordingFeishuOAuthClient(null, rejection, null));

        assertThatExceptionOfType(FeishuAuthenticationRejectedException.class)
                .isThrownBy(() -> provider.authenticate(REQUEST))
                .isSameAs(rejection);
    }

    @Test
    void propagatesUserInfoRejection() {
        FeishuAuthenticationRejectedException rejection = new FeishuAuthenticationRejectedException();
        RecordingFeishuOAuthClient client = new RecordingFeishuOAuthClient(
                new FeishuUser("ou_open", "on_union", "Test User"), null, rejection);
        FeishuAuthenticationProvider provider = new FeishuAuthenticationProvider(PROPERTIES, client);

        assertThatExceptionOfType(FeishuAuthenticationRejectedException.class)
                .isThrownBy(() -> provider.authenticate(REQUEST))
                .isSameAs(rejection);
    }

    @Test
    void wrapsUnexpectedClientFailure() {
        IllegalStateException failure = new IllegalStateException("feishu client broke");
        FeishuAuthenticationProvider provider = new FeishuAuthenticationProvider(
                PROPERTIES, new RecordingFeishuOAuthClient(null, failure, null));

        assertThatExceptionOfType(AuthenticationProviderException.class)
                .isThrownBy(() -> provider.authenticate(REQUEST))
                .withMessage("authentication provider failed: feishu")
                .withCause(failure);
    }

    private static FeishuAuthenticationProvider providerWithUser(String openId, String unionId) {
        return new FeishuAuthenticationProvider(
                PROPERTIES, new RecordingFeishuOAuthClient(new FeishuUser(openId, unionId, "Test User")));
    }

    private static final class RecordingFeishuOAuthClient implements FeishuOAuthClient {

        private static final String ISSUED_TOKEN = "test-user-access-token";

        private final FeishuUser user;
        private final RuntimeException tokenFailure;
        private final RuntimeException userFailure;
        private String exchangedCode;
        private String presentedToken;

        private RecordingFeishuOAuthClient(FeishuUser user) {
            this(user, null, null);
        }

        private RecordingFeishuOAuthClient(
                FeishuUser user, RuntimeException tokenFailure, RuntimeException userFailure) {
            this.user = user;
            this.tokenFailure = tokenFailure;
            this.userFailure = userFailure;
        }

        @Override
        public String userAccessToken(String code) {
            if (tokenFailure != null) {
                throw tokenFailure;
            }
            this.exchangedCode = code;
            return ISSUED_TOKEN;
        }

        @Override
        public FeishuUser user(String userAccessToken) {
            if (userFailure != null) {
                throw userFailure;
            }
            this.presentedToken = userAccessToken;
            return user;
        }
    }
}