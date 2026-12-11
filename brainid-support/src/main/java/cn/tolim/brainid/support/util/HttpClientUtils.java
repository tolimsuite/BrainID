package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpResponse;
import org.apache.http.NameValuePair;
import org.apache.http.client.HttpClient;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.*;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.client.utils.URLEncodedUtils;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@SuppressWarnings("DuplicatedCode")
@Slf4j
public class HttpClientUtils {

  private static final int CONN_TIME_OUT = 3000000;
  private static final int READ_TIME_OUT = 3000000;
  private static final String UTF8 = "UTF-8";

  public static String client(String url, HttpMethod method, MultiValueMap<String, String> params) {
    RestClient client = RestClient.create();
    try {
      RestClient.RequestBodySpec request =
          client.method(method).uri(url).contentType(MediaType.APPLICATION_FORM_URLENCODED);
      if (params != null) {
        request.body(params);
      }
      return request.retrieve().body(String.class);
    } catch (RestClientException e) {
      log.error(Messages.get("log.support.http.request_failed"), e);
    }
    return "-";
  }

  public static String post(String url, Map<String, String> paramMap) throws IOException {

    HttpClient httpClient = HttpClientBuilder.create().build();
    HttpPost httpPost = new HttpPost(url);
    List<NameValuePair> formParams = setHttpParams(paramMap);
    UrlEncodedFormEntity param = new UrlEncodedFormEntity(formParams, UTF8);
    httpPost.setEntity(param);
    HttpResponse response = httpClient.execute(httpPost);
    String httpEntityContent = getHttpEntityContent(response);
    httpPost.abort();
    return httpEntityContent;
  }

  public static String post(String url, String data) throws IOException {

    HttpClient httpClient = HttpClientBuilder.create().build();
    HttpPost httpPost = new HttpPost(url);
    httpPost.setHeader("Content-Type", "text/json; charset=utf-8");
    httpPost.setEntity(new StringEntity(URLEncoder.encode(data, StandardCharsets.UTF_8)));
    HttpResponse response = httpClient.execute(httpPost);
    String httpEntityContent = getHttpEntityContent(response);
    httpPost.abort();
    return httpEntityContent;
  }

  public static String get(String url) throws IOException {

    HttpClient httpClient = HttpClientBuilder.create().build();
    HttpGet httpGet = new HttpGet();
    httpGet.setURI(URI.create(url));
    HttpResponse response = httpClient.execute(httpGet);
    String httpEntityContent = getHttpEntityContent(response);
    httpGet.abort();
    return httpEntityContent;
  }

  public static String get(String url, Map<String, String> paramMap) {
    String httpEntityContent;

    try {

      HttpClient httpClient = HttpClientBuilder.create().build();
      HttpGet httpGet = new HttpGet();

      RequestConfig requestConfig =
          RequestConfig.custom()
              .setConnectTimeout(5000)
              .setConnectionRequestTimeout(1000)
              .setSocketTimeout(60000)
              .build();
      httpGet.setConfig(requestConfig);
      List<NameValuePair> formParams = setHttpParams(paramMap);
      String param = URLEncodedUtils.format(formParams, UTF8);
      URL urL = new URL(url + "?" + param);
      URI uri = new URI(urL.getProtocol(), urL.getHost(), urL.getPath(), urL.getQuery(), null);
      httpGet.setURI(uri);
      HttpResponse response = httpClient.execute(httpGet);
      httpEntityContent = getHttpEntityContent(response);
      httpGet.abort();
    } catch (Exception e) {
      throw new RuntimeException();
    }
    return httpEntityContent;
  }

  public static String put(String url, Map<String, String> paramMap) throws IOException {

    HttpClient httpClient = HttpClientBuilder.create().build();
    HttpPut httpPut = new HttpPut(url);
    List<NameValuePair> formParams = setHttpParams(paramMap);
    UrlEncodedFormEntity param = new UrlEncodedFormEntity(formParams, UTF8);
    httpPut.setEntity(param);
    HttpResponse response = httpClient.execute(httpPut);
    String httpEntityContent = getHttpEntityContent(response);
    httpPut.abort();
    return httpEntityContent;
  }

  public static String delete(String url) throws IOException {

    HttpClient httpClient = HttpClientBuilder.create().build();
    HttpDelete httpDelete = new HttpDelete();
    httpDelete.setURI(URI.create(url));
    HttpResponse response = httpClient.execute(httpDelete);
    String httpEntityContent = getHttpEntityContent(response);
    httpDelete.abort();
    return httpEntityContent;
  }

  public static String delete(String url, Map<String, String> paramMap) throws IOException {

    HttpClient httpClient = HttpClientBuilder.create().build();
    HttpDelete httpDelete = new HttpDelete();
    List<NameValuePair> formParams = setHttpParams(paramMap);
    String param = URLEncodedUtils.format(formParams, UTF8);
    httpDelete.setURI(URI.create(url + "?" + param));
    HttpResponse response = httpClient.execute(httpDelete);
    String httpEntityContent = getHttpEntityContent(response);
    httpDelete.abort();
    return httpEntityContent;
  }

  private static List<NameValuePair> setHttpParams(Map<String, String> paramMap) {
    List<NameValuePair> formParams = new ArrayList<>();
    Set<Entry<String, String>> set = paramMap.entrySet();
    for (Entry<String, String> entry : set) {
      formParams.add(new BasicNameValuePair(entry.getKey(), entry.getValue()));
    }
    return formParams;
  }

  private static String getHttpEntityContent(HttpResponse response) throws IOException {
    org.apache.http.HttpEntity entity = response.getEntity();
    if (entity != null) {
      InputStream is = entity.getContent();
      BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
      String line = br.readLine();
      StringBuilder sb = new StringBuilder();
      while (line != null) {
        sb.append(line).append("\n");
        line = br.readLine();
      }
      return sb.toString();
    }
    return "";
  }

  public static String doGet(String url, Map<String, String> param) {

    CloseableHttpClient httpClient = HttpClients.createDefault();
    String resultString = "";
    CloseableHttpResponse response = null;
    try {

      URIBuilder builder = new URIBuilder(url);
      if (param != null) {
        for (String key : param.keySet()) {
          builder.addParameter(key, param.get(key));
        }
      }
      URI uri = builder.build();

      HttpGet httpGet = new HttpGet(uri);

      response = httpClient.execute(httpGet);

      if (response.getStatusLine().getStatusCode() == HttpStatus.OK.value()) {
        resultString = EntityUtils.toString(response.getEntity(), UTF8);
      }
    } catch (Exception e) {
      log.error(Messages.get("log.support.http.request_failed"), e);
    } finally {
      try {
        if (response != null) {
          response.close();
        }
        httpClient.close();
      } catch (IOException e) {
        log.error(Messages.get("log.support.http.request_failed"), e);
      }
    }
    return resultString;
  }

  public static String doGet(String url) {
    return doGet(url, null);
  }

  public static String doPost(String url, Map<String, String> param) {

    CloseableHttpClient httpClient = HttpClients.createDefault();
    CloseableHttpResponse response = null;
    String resultString;
    try {

      HttpPost httpPost = new HttpPost(url);

      if (param != null) {
        List<NameValuePair> paramList = new ArrayList<>();
        for (String key : param.keySet()) {
          paramList.add(new BasicNameValuePair(key, param.get(key)));
        }

        UrlEncodedFormEntity entity = new UrlEncodedFormEntity(paramList);
        httpPost.setEntity(entity);
      }

      response = httpClient.execute(httpPost);
      resultString = EntityUtils.toString(response.getEntity(), UTF8);
    } catch (Exception e) {
      log.error(Messages.get("log.support.http.request_failed"), e);
      throw new RuntimeException(HttpStatus.INTERNAL_SERVER_ERROR.toString());
    } finally {
      try {
        assert response != null;
        response.close();
      } catch (IOException e) {
        log.error(Messages.get("log.support.http.request_failed"), e);
      }
    }

    return resultString;
  }

  public static String doPost(String url) {
    return doPost(url, null);
  }

  public static String doPostJson(String url, String json) {

    CloseableHttpClient httpClient = HttpClients.createDefault();
    CloseableHttpResponse response = null;
    String resultString = "";
    try {

      HttpPost httpPost = new HttpPost(url);

      StringEntity entity = new StringEntity(json, ContentType.APPLICATION_JSON);
      httpPost.setEntity(entity);

      response = httpClient.execute(httpPost);
      resultString = EntityUtils.toString(response.getEntity(), UTF8);
    } catch (Exception e) {
      log.error(Messages.get("log.support.http.request_failed"), e);
    } finally {
      try {
        assert response != null;
        response.close();
      } catch (IOException e) {
        log.error(Messages.get("log.support.http.request_failed"), e);
      }
    }

    return resultString;
  }

  public static String postRequestByFormEntity(String url, UrlEncodedFormEntity param) {
    String res = null;
    try {
      HttpPost httpPost = new HttpPost(url);
      httpPost.setEntity(param);
      log.info("{}", httpPost);
      CloseableHttpClient client = HttpClients.createDefault();
      CloseableHttpResponse response = client.execute(httpPost);
      if (response.getStatusLine().getStatusCode() == HttpStatus.OK.value()) {
        org.apache.http.HttpEntity entity = response.getEntity();
        res = EntityUtils.toString(entity, UTF8);
        response.close();
        client.close();
      }
      return res;
    } catch (Exception e) {
      throw new RuntimeException(String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR.value()));
    }
  }

  public static UrlEncodedFormEntity buildPairList(Map<String, String> param) {
    try {
      List<NameValuePair> list = new ArrayList<>();
      for (Entry<String, String> item : param.entrySet()) {
        list.add(new BasicNameValuePair(item.getKey(), item.getValue()));
      }
      log.info("{}", list);
      return new UrlEncodedFormEntity(list, UTF8);
    } catch (Exception e) {
      throw new RuntimeException(String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR.value()));
    }
  }

  public static void outPrint(HttpServletResponse response, Object obj) {
    PrintWriter out = null;
    try {
      log.debug(Messages.get("log.support.http.writing_response"));
      response.setContentType("text/html;charset=UTF8");
      response.setHeader("progma", "no-cache");
      response.setHeader("Cache-Control", "no-cache");
      out = response.getWriter();
      out.print(obj);
    } catch (IOException e) {
      log.error(Messages.get("log.support.http.request_failed"), e);
    } finally {
      assert out != null;
      out.flush();
      out.close();
    }
  }
}
