package cn.tolim.brainid.protocol.cas;

import cn.tolim.brainid.support.i18n.Messages;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

public class RestClientCasProxyCallback implements CasProxyCallback {

  private static final Logger logger = LoggerFactory.getLogger(RestClientCasProxyCallback.class);

  private final RestClient restClient;

  public RestClientCasProxyCallback() {
    HttpClient httpClient =
        HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(Duration.ofSeconds(5));
    this.restClient = RestClient.builder().requestFactory(requestFactory).build();
  }

  @Override
  public boolean validate(String pgtUrl, String pgtId, String pgtIou) {
    String uri =
        UriComponentsBuilder.fromUriString(pgtUrl)
            .queryParam("pgtId", pgtId)
            .queryParam("pgtIou", pgtIou)
            .build()
            .encode()
            .toUriString();
    try {
      return Boolean.TRUE.equals(
          restClient
              .get()
              .uri(uri)
              .exchange((request, response) -> response.getStatusCode().is2xxSuccessful()));
    } catch (RestClientException e) {
      logger.warn(Messages.get("log.protocol.cas.proxy_callback_failed", pgtUrl), e);
      return false;
    }
  }
}
