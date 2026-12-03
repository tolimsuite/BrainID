package cn.tolim.brainid.communal.core.http;

import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import org.apache.http.HttpEntity;
import org.apache.http.NameValuePair;
import org.apache.http.ParseException;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.*;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.Map.Entry;

@Component
public class HttpRequestAdapter {
    private static final Logger _logger = LoggerFactory.getLogger(HttpRequestAdapter.class);
    HashMap<String, String> headers = new HashMap<String, String>();
    private String mediaType = ContentType.APPLICATION_FORM;

    public HttpRequestAdapter() {
    }

    public HttpRequestAdapter(String mediaType) {
        this.mediaType = mediaType;
    }

    public String post(String url, Map<String, Object> parameterMap) {
        setContentType(ContentType.APPLICATION_FORM);
        return post(url, parameterMap, headers);
    }

    public HttpRequestAdapter addHeaderAuthorizationBearer(String token) {
        headers.put("Authorization", AuthorizationHeaderUtils.createBearer(token));
        return this;
    }

    public HttpRequestAdapter addHeaderAuthorizationBasic(String username, String password) {
        headers.put("Authorization", AuthorizationHeaderUtils.createBasic(username, password));
        return this;
    }

    public HttpRequestAdapter setContentType(String contentType) {
        headers.put("Content-Type", contentType);
        return this;
    }

    public HttpRequestAdapter addHeader(String name, String value) {
        headers.put(name, value);
        return this;
    }

    public String post(String url, Map<String, Object> parameterMap, HashMap<String, String> headers) {
        HttpPost httpMethod = new HttpPost(url);
        setRequestConfig(httpMethod);
        buildHeader(httpMethod, headers);

        if (null != parameterMap && parameterMap.size() > 0) {
            if (mediaType.equals(ContentType.APPLICATION_FORM)) {
                httpMethod.setEntity(buildFormEntity(parameterMap));
            } else if (mediaType.equals(ContentType.APPLICATION_JSON)) {
                String jsonString = JsonUtils.toString(parameterMap);
                StringEntity stringEntity = new StringEntity(jsonString, StandardCharsets.UTF_8);
                stringEntity.setContentType(ContentType.APPLICATION_JSON);
                httpMethod.setEntity(stringEntity);
            }
            _logger.debug("POST {} with content type {}", redactUrl(url), mediaType);
        }

        try (CloseableHttpClient httpClient = HttpClients.createDefault();
             CloseableHttpResponse httpResponse = httpClient.execute(httpMethod)) {
            return resolveHttpResponse(httpResponse);
        } catch (IOException e) {
            _logger.error("Failed to execute HTTP POST: {}", redactUrl(url), e);
            throw new IllegalStateException("Failed to execute HTTP POST: " + redactUrl(url), e);
        }
    }


    public String post(String url, Object data) {
        HttpPost httpMethod = new HttpPost(url);
        setRequestConfig(httpMethod);
        buildHeader(httpMethod, headers);

        String jsonString = JsonUtils.toString(data);
        StringEntity stringEntity = new StringEntity(jsonString, StandardCharsets.UTF_8);
        stringEntity.setContentType(ContentType.APPLICATION_JSON);
        httpMethod.setEntity(stringEntity);
        _logger.debug("POST {} with content type {}", redactUrl(url), ContentType.APPLICATION_JSON);

        try (CloseableHttpClient httpClient = HttpClients.createDefault();
             CloseableHttpResponse httpResponse = httpClient.execute(httpMethod)) {
            return resolveHttpResponse(httpResponse);
        } catch (IOException e) {
            _logger.error("Failed to execute HTTP POST: {}", redactUrl(url), e);
            throw new IllegalStateException("Failed to execute HTTP POST: " + redactUrl(url), e);
        }
    }

    public String put(String url, Object data) {
        HttpPut httpMethod = new HttpPut(url);
        setRequestConfig(httpMethod);
        buildHeader(httpMethod, headers);

        String jsonString = JsonUtils.toString(data);
        StringEntity stringEntity = new StringEntity(jsonString, StandardCharsets.UTF_8);
        stringEntity.setContentType(ContentType.APPLICATION_JSON);
        httpMethod.setEntity(stringEntity);
        _logger.debug("PUT {} with content type {}", redactUrl(url), ContentType.APPLICATION_JSON);

        try (CloseableHttpClient httpClient = HttpClients.createDefault();
             CloseableHttpResponse httpResponse = httpClient.execute(httpMethod)) {
            return resolveHttpResponse(httpResponse);
        } catch (IOException e) {
            _logger.error("Failed to execute HTTP PUT: {}", redactUrl(url), e);
            throw new IllegalStateException("Failed to execute HTTP PUT: " + redactUrl(url), e);
        }
    }


    public String get(String url) {
        headers.put("Content-Type", ContentType.APPLICATION_FORM);
        return get(url, headers);
    }

    public String get(String url, HashMap<String, String> headers) {
        HttpGet httpMethod = new HttpGet(url);
        setRequestConfig(httpMethod);
        buildHeader(httpMethod, headers);

        try (CloseableHttpClient httpClient = HttpClients.createDefault();
             CloseableHttpResponse httpResponse = httpClient.execute(httpMethod)) {
            return resolveHttpResponse(httpResponse);
        } catch (IOException e) {
            _logger.error("Failed to execute HTTP GET: {}", redactUrl(url), e);
            throw new IllegalStateException("Failed to execute HTTP GET: " + redactUrl(url), e);
        }
    }

    public String delete(String url) {
        HttpDelete httpMethod = new HttpDelete(url);
        setRequestConfig(httpMethod);
        buildHeader(httpMethod, headers);

        try (CloseableHttpClient httpClient = HttpClients.createDefault();
             CloseableHttpResponse httpResponse = httpClient.execute(httpMethod)) {
            return resolveHttpResponse(httpResponse);
        } catch (IOException e) {
            _logger.error("Failed to execute HTTP DELETE: {}", redactUrl(url), e);
            throw new IllegalStateException("Failed to execute HTTP DELETE: " + redactUrl(url), e);
        }
    }

    String resolveHttpResponse(CloseableHttpResponse httpResponse) throws ParseException, IOException {
        HttpEntity entity = httpResponse.getEntity();
        String content = EntityUtils.toString(entity);
        HttpStatus httpStatus = HttpStatus.valueOf(httpResponse.getStatusLine().getStatusCode());
        _logger.debug("Http Response HttpStatus {} ", httpStatus);
        _logger.trace("Http Response Content length {} ", content.length());
        return content;
    }

    void buildHeader(HttpRequestBase httpRequest, HashMap<String, String> headers) {
        if (null != headers && headers.size() > 0) {
            Set<Entry<String, String>> entrySet = headers.entrySet();
            Iterator<Entry<String, String>> iterator = entrySet.iterator();
            while (iterator.hasNext()) {
                Entry<String, String> mapEntry = iterator.next();
                _logger.trace("Request header name {}", mapEntry.getKey());
                httpRequest.addHeader(mapEntry.getKey(), mapEntry.getValue());
            }
        }
    }

    UrlEncodedFormEntity buildFormEntity(Map<String, Object> parameterMap) {
        List<NameValuePair> nvps = new ArrayList<NameValuePair>();
        Set<Entry<String, Object>> entrySet = parameterMap.entrySet();
        Iterator<Entry<String, Object>> iterator = entrySet.iterator();
        while (iterator.hasNext()) {
            Entry<String, Object> mapEntry = iterator.next();
            _logger.debug("Form parameter name {}", mapEntry.getKey());
            nvps.add(new BasicNameValuePair(mapEntry.getKey(), mapEntry.getValue().toString()));
        }

        return new UrlEncodedFormEntity(nvps, StandardCharsets.UTF_8);
    }

    void setRequestConfig(HttpRequestBase httpMethod) {
        RequestConfig requestConfig = RequestConfig.custom().setConnectTimeout(35000)
                .setConnectionRequestTimeout(35000)
                .setSocketTimeout(60000)
                .build();
        httpMethod.setConfig(requestConfig);
    }

    private static String redactUrl(String url) {
        int queryIndex = url.indexOf('?');
        if (queryIndex < 0) {
            return url;
        }
        return url.substring(0, queryIndex) + "?***";
    }

}
