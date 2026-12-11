package cn.tolim.brainid.identitysource.feishu.client;

import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.ACCESS_TOKEN_URL;
import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.LOGGER_NAME;

import cn.tolim.brainid.identitysource.core.client.AbstractIdentitySourceClient;
import cn.tolim.brainid.identitysource.core.exception.ApiCallException;
import cn.tolim.brainid.identitysource.feishu.FeiShuConfig;
import cn.tolim.brainid.identitysource.feishu.domain.request.GetAccessTokenRequest;
import cn.tolim.brainid.identitysource.feishu.domain.response.GetAccessTokenResponse;
import cn.tolim.brainid.support.i18n.Messages;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;

@SuppressWarnings("DuplicatedCode")
@Slf4j(topic = LOGGER_NAME)
public abstract class AbstractFeiShuClient extends AbstractIdentitySourceClient<FeiShuConfig> {

  private Cache<String, String> cache;

  protected RestClient restClient;

  protected AbstractFeiShuClient(FeiShuConfig config) {
    super(config);
    this.restClient = RestClient.create();
    String token = getAccessToken();
    if (cache != null) {
      cache.put(ACCESS_KEY, token);
    }
  }

  protected String getAccessToken() {
    if (cache != null && cache.getIfPresent(ACCESS_KEY) != null) {
      return cache.getIfPresent(ACCESS_KEY);
    }
    GetAccessTokenRequest request =
        new GetAccessTokenRequest(getConfig().getAppId(), getConfig().getAppSecret());
    log.debug(
        Messages.get("log.identity_source.feishu.request_access_token", getConfig().getAppId()));
    GetAccessTokenResponse response = postToken(request);
    Assert.notNull(response, "Feishu access token response is empty");
    if (response.isSuccess()) {
      cache =
          CacheBuilder.newBuilder()
              .concurrencyLevel(Runtime.getRuntime().availableProcessors())
              .expireAfterWrite(response.getExpire(), TimeUnit.SECONDS)
              .build();
      cache.put(ACCESS_KEY, response.getTenantAccessToken());
      return cache.getIfPresent(ACCESS_KEY);
    }
    log.error(Messages.get("log.identity_source.feishu.obtain_access_token_failed"));
    throw new ApiCallException(Messages.get("error.identity_source.feishu.access_token_failed"));
  }

  private GetAccessTokenResponse postToken(Object request) {
    return restClient
        .post()
        .uri(ACCESS_TOKEN_URL)
        .contentType(MediaType.APPLICATION_JSON)
        .body(request)
        .retrieve()
        .body(GetAccessTokenResponse.class);
  }

  public void setRestClient(RestClient restClient) {
    Assert.notNull(restClient, "restClient cannot be null");
    this.restClient = restClient;
  }
}
