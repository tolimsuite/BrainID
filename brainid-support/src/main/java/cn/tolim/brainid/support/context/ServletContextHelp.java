package cn.tolim.brainid.support.context;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;
import static org.springframework.http.HttpMethod.GET;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.JsonNode;

@Slf4j
public final class ServletContextHelp {

  private static final List<MediaType> MEDIA_TYPES_ALL = Collections.singletonList(MediaType.ALL);

  public static HttpServletRequest getRequest() {
    return ((ServletRequestAttributes)
            Objects.requireNonNull(RequestContextHolder.getRequestAttributes()))
        .getRequest();
  }

  public static HttpServletResponse getResponse() {
    return ((ServletRequestAttributes)
            Objects.requireNonNull(RequestContextHolder.getRequestAttributes()))
        .getResponse();
  }

  public static HttpSession getSession() {
    return getRequest().getSession();
  }

  public static HttpSession getSession(boolean create) {
    return getRequest().getSession(create);
  }

  public static void setAttribute(String name, Object value) {
    getSession().setAttribute(name, value);
  }

  public static Object getAttribute(String name) {
    return getSession().getAttribute(name);
  }

  public static void removeAttribute(String name) {
    getSession().removeAttribute(name);
  }

  public static String getParameter(String name) {
    return getRequest().getParameter(name);
  }

  public static Object getParameterObject(HttpServletRequest request, Object obj) {
    Map<String, String> map = getParameterMap(request);
    BeanWrapper wrapper = PropertyAccessorFactory.forBeanPropertyAccess(obj);
    wrapper.setAutoGrowNestedPaths(true);
    wrapper.setPropertyValues(map);
    return wrapper.getWrappedInstance();
  }

  public static Map<String, String> getParameterMap(HttpServletRequest request) {
    Map<String, String> map = new HashMap<>(16);
    Enumeration<String> paramNames = request.getParameterNames();
    while (paramNames.hasMoreElements()) {
      String paramName = paramNames.nextElement();
      String[] paramValues = request.getParameterValues(paramName);
      if (paramValues.length == 1) {
        String paramValue = paramValues[0];
        if (paramValue.length() != 0) {
          map.put(paramName, paramValue);
        }
      }
    }
    return map;
  }

  public static Cookie readCookieByName(HttpServletRequest request, String name) {
    Map<String, Cookie> cookieMap = readCookieAll(request);
    return cookieMap.getOrDefault(name, null);
  }

  private static Map<String, Cookie> readCookieAll(HttpServletRequest request) {
    Map<String, Cookie> cookieMap = new HashMap<>(16);
    Cookie[] cookies = request.getCookies();
    if (null != cookies) {
      for (Cookie cookie : cookies) {
        cookieMap.put(cookie.getName(), cookie);
      }
    }
    return cookieMap;
  }

  public static HttpServletResponse setCookie(
      HttpServletResponse response, String name, String value, String path, int time) {

    Cookie cookie = new Cookie(name, value);
    cookie.setPath(path);

    URLEncoder.encode(value, StandardCharsets.UTF_8);

    cookie.setMaxAge(time);

    response.addCookie(cookie);
    return response;
  }

  public static String getServerRootPath(HttpServletRequest request) {
    return request.getScheme()
        + "://"
        + request.getServerName()
        + COLON
        + request.getServerPort()
        + request.getContextPath()
        + "/";
  }

  public static boolean acceptIncludeTextHtml(HttpServletRequest request) {
    for (MediaType mediaType : getAcceptedMediaTypes(request)) {
      if (mediaType.includes(MediaType.TEXT_HTML)) {
        return true;
      }
    }
    return false;
  }

  public static List<MediaType> getAcceptedMediaTypes(HttpServletRequest request) {
    String acceptHeader = request.getHeader(HttpHeaders.ACCEPT);
    if (org.springframework.util.StringUtils.hasText(acceptHeader)) {
      return MediaType.parseMediaTypes(acceptHeader);
    }
    return MEDIA_TYPES_ALL;
  }

  public static JsonNode getRequestJsonObject(HttpServletRequest request) throws IOException {
    String json = getRequestJsonString(request);
    return JsonUtils.readTree(json);
  }

  public static String getRequestJsonString(HttpServletRequest request) throws IOException {
    String submitMethod = request.getMethod();

    if (GET.name().equals(submitMethod)) {
      return new String(
              request.getQueryString().getBytes(StandardCharsets.ISO_8859_1),
              StandardCharsets.UTF_8)
          .replaceAll("%22", "\"");
    } else {
      return getRequestPostStr(request);
    }
  }

  public static byte[] getRequestPostBytes(HttpServletRequest request) throws IOException {
    int contentLength = request.getContentLength();
    if (contentLength < 0) {
      return null;
    }
    byte[] buffer = new byte[contentLength];
    for (int i = 0; i < contentLength; ) {

      int read = request.getInputStream().read(buffer, i, contentLength - i);
      if (read == -1) {
        break;
      }
      i += read;
    }
    return buffer;
  }

  public static String getRequestPostStr(HttpServletRequest request) throws IOException {
    byte[] buffer = getRequestPostBytes(request);
    String charEncoding = request.getCharacterEncoding();
    if (charEncoding == null) {
      charEncoding = "UTF-8";
    }
    return new String(buffer != null ? buffer : new byte[0], charEncoding);
  }

  @SuppressWarnings("AlibabaUndefineMagicConstant")
  public static Map<String, String> getParameterForUrl(String url) {
    Map<String, String> map = new HashMap<>(16);
    try {
      url = URLDecoder.decode(url, StandardCharsets.UTF_8);
      if (url.indexOf('?') != -1) {
        final String contents = url.substring(url.indexOf('?') + 1);
        String[] keyValues = contents.split("&");
        for (String keyValue : keyValues) {
          String key = keyValue.substring(0, keyValue.indexOf("="));
          String value = keyValue.substring(keyValue.indexOf("=") + 1);
          map.put(key, value);
        }
      }
    } catch (Exception e) {
      log.error(Messages.get("log.support.web.parse_form_parameters_failed"), e);
    }
    return map;
  }
}
