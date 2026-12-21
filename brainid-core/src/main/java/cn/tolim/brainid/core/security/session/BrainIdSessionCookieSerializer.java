package cn.tolim.brainid.core.security.session;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseCookie;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

/**
 * Stores one session id per application in a single parent-domain BrainID cookie.
 *
 * <p>Each application keeps its own Spring Session namespace but contributes one slot to the
 * shared cookie. Applications never write over another application's session id. A raw cookie
 * value is accepted for the OIDC back-channel logout handler, which replays a session id as the
 * session cookie value.
 */
public class BrainIdSessionCookieSerializer implements CookieSerializer {

  private static final String VALUE_PREFIX = "v1.";
  private static final String REQUEST_ATTRIBUTE =
      BrainIdSessionCookieSerializer.class.getName() + ".values";

  private final String applicationId;

  private final String cookieName;

  private final String domain;

  private final String sameSite;

  private final boolean secure;

  private final boolean httpOnly;

  public BrainIdSessionCookieSerializer(
      String applicationId,
      String cookieName,
      String domain,
      String sameSite,
      boolean secure,
      boolean httpOnly) {
    Assert.hasText(applicationId, "applicationId cannot be empty");
    Assert.hasText(cookieName, "cookieName cannot be empty");
    Assert.hasText(sameSite, "sameSite cannot be empty");
    this.applicationId = applicationId;
    this.cookieName = cookieName;
    this.domain = domain;
    this.sameSite = sameSite;
    this.secure = secure;
    this.httpOnly = httpOnly;
  }

  @Override
  public void writeCookieValue(CookieValue cookieValue) {
    HttpServletRequest request = cookieValue.getRequest();
    Map<String, String> values = new LinkedHashMap<>(readSlots(request));
    String sessionId = cookieValue.getCookieValue();
    if (StringUtils.hasText(sessionId)) {
      values.put(this.applicationId, sessionId);
    } else {
      values.remove(this.applicationId);
    }
    request.setAttribute(REQUEST_ATTRIBUTE, Map.copyOf(values));

    ResponseCookie.ResponseCookieBuilder cookie =
        ResponseCookie.from(this.cookieName, values.isEmpty() ? "" : encode(values))
            .path("/")
            .secure(this.secure)
            .httpOnly(this.httpOnly)
            .sameSite(this.sameSite);
    if (StringUtils.hasText(this.domain)) {
      cookie.domain(this.domain);
    }
    if (values.isEmpty()) {
      cookie.maxAge(0);
    } else if (StringUtils.hasText(sessionId) && cookieValue.getCookieMaxAge() >= 0) {
      cookie.maxAge(cookieValue.getCookieMaxAge());
    }
    cookieValue.getResponse().addHeader("Set-Cookie", cookie.build().toString());
  }

  @Override
  public List<String> readCookieValues(HttpServletRequest request) {
    String sessionId = readSlots(request).get(this.applicationId);
    return StringUtils.hasText(sessionId) ? List.of(sessionId) : List.of();
  }

  @SuppressWarnings("unchecked")
  private Map<String, String> readSlots(HttpServletRequest request) {
    Object cached = request.getAttribute(REQUEST_ATTRIBUTE);
    if (cached instanceof Map<?, ?>) {
      return (Map<String, String>) cached;
    }
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return Map.of();
    }
    for (Cookie cookie : cookies) {
      if (!this.cookieName.equals(cookie.getName())) {
        continue;
      }
      Map<String, String> parsed = decode(cookie.getValue());
      if (parsed != null) {
        return parsed;
      }
      // OidcBackChannelLogoutHandler replays a raw session id as the cookie value.
      if (StringUtils.hasText(cookie.getValue()) && !cookie.getValue().startsWith(VALUE_PREFIX)) {
        return Map.of(this.applicationId, cookie.getValue());
      }
    }
    return Map.of();
  }

  private static String encode(Map<String, String> values) {
    String raw =
        values.entrySet().stream()
            .map(entry -> entry.getKey() + "=" + entry.getValue())
            .reduce((left, right) -> left + "&" + right)
            .orElse("");
    return VALUE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

  private static Map<String, String> decode(String cookieValue) {
    if (!cookieValue.startsWith(VALUE_PREFIX)) {
      return null;
    }
    try {
      String raw =
          new String(
              Base64.getUrlDecoder().decode(cookieValue.substring(VALUE_PREFIX.length())),
              StandardCharsets.UTF_8);
      Map<String, String> values = new LinkedHashMap<>();
      for (String entry : raw.split("&")) {
        int separator = entry.indexOf('=');
        if (separator <= 0 || separator == entry.length() - 1) {
          return null;
        }
        values.put(entry.substring(0, separator), entry.substring(separator + 1));
      }
      return Map.copyOf(values);
    } catch (IllegalArgumentException exception) {
      return null;
    }
  }
}
