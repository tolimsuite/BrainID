package cn.tolim.brainid.support.util;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class RestClientUtils {

  private final RestClient restClient;

  public RestClientUtils(RestClient.Builder builder) {
    this.restClient = builder.build();
  }

  public String get(String url) {
    return get(url, null);
  }

  public String get(String url, Map<String, String> params) {
    return get(url, params, null);
  }

  public String get(String url, Map<String, String> params, Map<String, String> headers) {
    return getExecute(url, params, headers);
  }

  public String postForm(String url, Map<String, String> params) {
    return postForm(url, params, null);
  }

  private String postForm(String url, Map<String, String> params, Map<String, String> headersMap) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
    if (!CollectionUtils.isEmpty(headersMap)) {
      headersMap.forEach(headers::add);
    }
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    if (!CollectionUtils.isEmpty(params)) {
      params.forEach(form::add);
    }
    return restClient
        .post()
        .uri(url)
        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
        .headers(target -> headers.forEach((name, values) -> target.addAll(name, values)))
        .body(form)
        .retrieve()
        .body(String.class);
  }

  private String getExecute(
      String url, Map<String, String> params, Map<String, String> headersMap) {
    HttpHeaders headers = new HttpHeaders();
    if (!CollectionUtils.isEmpty(headersMap)) {
      headersMap.forEach(headers::add);
    }
    UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(url);
    if (!CollectionUtils.isEmpty(params)) {
      params.forEach(builder::queryParam);
    }
    return restClient
        .get()
        .uri(builder.build().encode().toUri())
        .headers(target -> headers.forEach((name, values) -> target.addAll(name, values)))
        .retrieve()
        .body(String.class);
  }

  public <T> T postJson(String url, Class<T> clazz) {
    return postJson(url, null, clazz, null);
  }

  public <T> T postAuth(String url, Object params, Class<T> clazz, String token) {
    Map<String, String> headerMap = new HashMap<>(16);
    headerMap.put("Authorization", "Bearer " + token);
    return postJson(url, params, clazz, headerMap);
  }

  public <T> T postJson(String url, Object json, Class<T> clazz) {
    return postJson(url, json, clazz, null);
  }

  public <T> T postJson(String url, Object json, Class<T> clazz, Map<String, String> headersMap) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (!CollectionUtils.isEmpty(headersMap)) {
      headersMap.forEach(headers::add);
    }
    RestClient.RequestBodySpec request =
        restClient
            .post()
            .uri(url)
            .contentType(MediaType.APPLICATION_JSON)
            .headers(target -> headers.forEach((name, values) -> target.addAll(name, values)));
    if (json != null) {
      request.body(json);
    }
    return request.retrieve().body(clazz);
  }

  public <T> T getAuth(
      String url, Object params, ParameterizedTypeReference<T> clazz, String token) {
    Map<String, String> headerMap = new HashMap<>(16);
    headerMap.put("Authorization", "Bearer " + token);
    return getJson(url, params, clazz, headerMap);
  }

  public <T> T getJson(
      String url,
      Object json,
      ParameterizedTypeReference<T> reference,
      Map<String, String> headersMap) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (!CollectionUtils.isEmpty(headersMap)) {
      headersMap.forEach(headers::add);
    }
    UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(url);
    if (Objects.nonNull(json)) {
      Map<?, ?> params = JsonUtils.convertValue(json, Map.class);
      params.forEach((key, value) -> builder.queryParam(String.valueOf(key), value));
    }
    return restClient
        .get()
        .uri(builder.build().encode().toUri())
        .headers(target -> headers.forEach((name, values) -> target.addAll(name, values)))
        .retrieve()
        .body(reference);
  }
}
