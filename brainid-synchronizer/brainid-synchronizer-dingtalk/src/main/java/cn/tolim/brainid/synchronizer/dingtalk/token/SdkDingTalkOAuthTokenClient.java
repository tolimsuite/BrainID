package cn.tolim.brainid.synchronizer.dingtalk.token;

import java.time.Clock;

import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTokenException;
import com.aliyun.dingtalkoauth2_1_0.Client;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenRequest;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenResponse;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenResponseBody;

public final class SdkDingTalkOAuthTokenClient implements DingTalkOAuthTokenClient {

    private final Client client;
    private final String appKey;
    private final String appSecret;
    private final Clock clock;

    public SdkDingTalkOAuthTokenClient(Client client, String appKey, String appSecret, Clock clock) {
        this.client = client;
        this.appKey = appKey;
        this.appSecret = appSecret;
        this.clock = clock;
    }

    @Override
    public DingTalkAccessToken fetch() {
        GetAccessTokenRequest request = new GetAccessTokenRequest()
                .setAppKey(appKey)
                .setAppSecret(appSecret);
        GetAccessTokenResponseBody body = requestToken(request).getBody();
        if (body == null) {
            throw new DingTalkTokenException("dingtalk oauth access token response returned no body");
        }
        String value = body.getAccessToken();
        if (value == null || value.isBlank()) {
            throw new DingTalkTokenException("dingtalk oauth access token response returned no access token");
        }
        Long expireIn = body.getExpireIn();
        if (expireIn == null || expireIn <= 0) {
            throw new DingTalkTokenException(
                    "dingtalk oauth access token response returned expireIn " + expireIn);
        }
        return new DingTalkAccessToken(value.strip(), clock.instant().plusSeconds(expireIn));
    }

    private GetAccessTokenResponse requestToken(GetAccessTokenRequest request) {
        try {
            return client.getAccessToken(request);
        } catch (Exception e) {
            throw new DingTalkTokenException("dingtalk oauth access token request failed", e);
        }
    }
}