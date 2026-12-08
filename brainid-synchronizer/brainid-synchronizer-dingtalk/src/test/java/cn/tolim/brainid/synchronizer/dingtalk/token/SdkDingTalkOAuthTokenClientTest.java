package cn.tolim.brainid.synchronizer.dingtalk.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTokenException;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenRequest;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenResponse;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenResponseBody;
import com.aliyun.teaopenapi.models.Config;
import org.junit.jupiter.api.Test;

class SdkDingTalkOAuthTokenClientTest {

    private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void sendsAppCredentialsAndComputesExpiry() throws Exception {
        StubSdkClient sdkClient = new StubSdkClient(response("token-1", 7200L));
        SdkDingTalkOAuthTokenClient client =
                new SdkDingTalkOAuthTokenClient(sdkClient, "app-key", "app-secret", CLOCK);

        DingTalkAccessToken token = client.fetch();

        assertThat(token.value()).isEqualTo("token-1");
        assertThat(token.expiresAt()).isEqualTo(NOW.plusSeconds(7200));
        assertThat(sdkClient.request().getAppKey()).isEqualTo("app-key");
        assertThat(sdkClient.request().getAppSecret()).isEqualTo("app-secret");
    }

    @Test
    void trimsTokenValue() throws Exception {
        StubSdkClient sdkClient = new StubSdkClient(response(" token-2 ", 60L));
        SdkDingTalkOAuthTokenClient client =
                new SdkDingTalkOAuthTokenClient(sdkClient, "app-key", "app-secret", CLOCK);

        assertThat(client.fetch().value()).isEqualTo("token-2");
    }

    @Test
    void rejectsResponseWithoutBody() throws Exception {
        StubSdkClient sdkClient = new StubSdkClient(new GetAccessTokenResponse());
        SdkDingTalkOAuthTokenClient client =
                new SdkDingTalkOAuthTokenClient(sdkClient, "app-key", "app-secret", CLOCK);

        assertThatThrownBy(client::fetch)
                .isInstanceOf(DingTalkTokenException.class)
                .hasMessageContaining("returned no body");
    }

    @Test
    void rejectsResponseWithoutAccessToken() throws Exception {
        StubSdkClient sdkClient = new StubSdkClient(response(" ", 7200L));
        SdkDingTalkOAuthTokenClient client =
                new SdkDingTalkOAuthTokenClient(sdkClient, "app-key", "app-secret", CLOCK);

        assertThatThrownBy(client::fetch)
                .isInstanceOf(DingTalkTokenException.class)
                .hasMessageContaining("returned no access token");
    }

    @Test
    void rejectsResponseWithoutExpireIn() throws Exception {
        StubSdkClient sdkClient = new StubSdkClient(response("token-3", null));
        SdkDingTalkOAuthTokenClient client =
                new SdkDingTalkOAuthTokenClient(sdkClient, "app-key", "app-secret", CLOCK);

        assertThatThrownBy(client::fetch)
                .isInstanceOf(DingTalkTokenException.class)
                .hasMessageContaining("returned expireIn null");
    }

    @Test
    void rejectsResponseWithNonPositiveExpireIn() throws Exception {
        StubSdkClient sdkClient = new StubSdkClient(response("token-4", 0L));
        SdkDingTalkOAuthTokenClient client =
                new SdkDingTalkOAuthTokenClient(sdkClient, "app-key", "app-secret", CLOCK);

        assertThatThrownBy(client::fetch)
                .isInstanceOf(DingTalkTokenException.class)
                .hasMessageContaining("returned expireIn 0");
    }

    @Test
    void translatesSdkFailureWithoutLeakingSecret() throws Exception {
        StubSdkClient sdkClient = new StubSdkClient(new IllegalStateException("sdk failure"));
        SdkDingTalkOAuthTokenClient client =
                new SdkDingTalkOAuthTokenClient(sdkClient, "app-key", "app-secret", CLOCK);

        assertThatThrownBy(client::fetch)
                .isInstanceOf(DingTalkTokenException.class)
                .hasMessageContaining("access token request failed")
                .hasMessageNotContaining("app-secret")
                .hasCauseInstanceOf(IllegalStateException.class);
    }

    private static GetAccessTokenResponse response(String accessToken, Long expireIn) {
        return new GetAccessTokenResponse().setBody(new GetAccessTokenResponseBody()
                .setAccessToken(accessToken)
                .setExpireIn(expireIn));
    }

    private static final class StubSdkClient extends com.aliyun.dingtalkoauth2_1_0.Client {

        private final GetAccessTokenResponse response;
        private final RuntimeException failure;
        private GetAccessTokenRequest request;

        private StubSdkClient(GetAccessTokenResponse response) throws Exception {
            super(new Config());
            this.response = response;
            this.failure = null;
        }

        private StubSdkClient(RuntimeException failure) throws Exception {
            super(new Config());
            this.response = null;
            this.failure = failure;
        }

        @Override
        public GetAccessTokenResponse getAccessToken(GetAccessTokenRequest request) {
            this.request = request;
            if (failure != null) {
                throw failure;
            }
            return response;
        }

        private GetAccessTokenRequest request() {
            return request;
        }
    }
}