package cn.tolim.brainid.identitysource.dingtalk.client;

import static cn.tolim.brainid.identitysource.dingtalk.DingTalkConstants.LOGGER_NAME;

import cn.tolim.brainid.identitysource.core.client.AbstractIdentitySourceClient;
import cn.tolim.brainid.identitysource.core.exception.ApiCallException;
import cn.tolim.brainid.identitysource.dingtalk.DingTalkConfig;
import cn.tolim.brainid.support.i18n.Messages;
import com.aliyun.dingtalkoauth2_1_0.Client;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenRequest;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenResponse;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenResponseBody;
import com.aliyun.teaopenapi.models.Config;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j(topic = LOGGER_NAME)
public abstract class AbstractDingTalkClient extends AbstractIdentitySourceClient<DingTalkConfig> {

  private Cache<String, String> cache;

  protected AbstractDingTalkClient(DingTalkConfig config) {
    super(config);
    String token = getAccessToken();
    if (cache != null) {
      cache.put(ACCESS_KEY, token);
    }
  }

  protected String getAccessToken() {
    try {
      DingTalkConfig config = getConfig();
      if (cache != null && cache.getIfPresent(ACCESS_KEY) != null) {
        return cache.getIfPresent(ACCESS_KEY);
      }
      Client client = createClient();
      GetAccessTokenRequest request =
          new GetAccessTokenRequest()
              .setAppKey(config.getAppKey())
              .setAppSecret(config.getAppSecret());
      log.debug(
          Messages.get("log.identity_source.dingtalk.request_access_token", config.getAppKey()));
      GetAccessTokenResponse accessToken = client.getAccessToken(request);
      GetAccessTokenResponseBody body = accessToken.getBody();
      cache =
          CacheBuilder.newBuilder()
              .concurrencyLevel(Runtime.getRuntime().availableProcessors())
              .expireAfterWrite(body.getExpireIn(), TimeUnit.SECONDS)
              .build();
      cache.put(ACCESS_KEY, body.getAccessToken());
      return cache.getIfPresent(ACCESS_KEY);
    } catch (Exception e) {
      log.error(Messages.get("log.identity_source.dingtalk.obtain_access_token_failed"), e);
      throw new ApiCallException(
          Messages.get("error.identity_source.dingtalk.access_token_failed"));
    }
  }

  public static Client createClient() {
    Config config = new Config();
    config.protocol = "https";
    config.regionId = "central";
    try {
      return new Client(config);
    } catch (Exception e) {
      log.error(Messages.get("log.identity_source.dingtalk.create_client_failed"), e);
      throw new ApiCallException(e.getMessage());
    }
  }
}
