package cn.tolim.brainid.communal.authentication.social.oauth.http;

import cn.tolim.brainid.communal.authentication.social.oauth.constant.MediaType;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;

public interface HttpClientAdapter {

    default AdapterHttpResponse postForm(String url, Map<String, String> params, HttpHeader header) {
        String body = params == null ? "" : params.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(entry.getValue() == null ? "" : entry.getValue(),
                        StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        HttpHeader formHeader = new HttpHeader();
        if (header != null) {
            header.getHeaders().forEach((key, value) -> {
                if (!"Content-Type".equalsIgnoreCase(key)) {
                    formHeader.add(key, value);
                }
            });
        }
        formHeader.add("Content-Type", MediaType.APPLICATION_FORM_URLENCODED);
        return post(url, body, formHeader);
    }

    AdapterHttpResponse get(String url);

    AdapterHttpResponse get(String url, Map<String, String> params, boolean encode);

    AdapterHttpResponse get(String url, Map<String, String> params, HttpHeader header, boolean encode);

    AdapterHttpResponse post(String url);

    AdapterHttpResponse post(String url, String data);

    AdapterHttpResponse post(String url, String data, HttpHeader header);

    AdapterHttpResponse post(String url, Map<String, String> params, boolean encode);

    AdapterHttpResponse post(String url, Map<String, String> params, HttpHeader header, boolean encode);
}
