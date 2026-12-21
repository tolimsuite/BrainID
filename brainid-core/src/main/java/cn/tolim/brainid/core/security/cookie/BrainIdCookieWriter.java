package cn.tolim.brainid.core.security.cookie;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.net.URLEncoder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.util.StringUtils;

public final class BrainIdCookieWriter {

  private BrainIdCookieWriter() {}

  public static void write(
      HttpServletResponse response,
      String name,
      String value,
      String domain,
      Duration maxAge,
      boolean httpOnly,
      String sameSite) {
    ResponseCookie.ResponseCookieBuilder builder =
        ResponseCookie.from(name, value)
            .path("/")
            .secure(true)
            .httpOnly(httpOnly)
            .sameSite(sameSite)
            .maxAge(maxAge);
    if (StringUtils.hasText(domain)) {
      builder.domain(domain);
    }
    response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
  }

  public static boolean hasCookie(HttpServletRequest request, String name) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return false;
    }
    for (Cookie cookie : cookies) {
      if (name.equals(cookie.getName()) && StringUtils.hasText(cookie.getValue())) {
        return true;
      }
    }
    return false;
  }

  public static String maskLoginIdentity(String identity) {
    if (!StringUtils.hasText(identity)) {
      return "";
    }
    String value = identity.trim();
    if (value.contains("@")) {
      int separator = value.indexOf('@');
      String local = value.substring(0, separator);
      String visible = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
      return visible + "***" + value.substring(separator);
    }
    if (value.chars().allMatch(Character::isDigit) && value.length() >= 7) {
      return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
    }
    if (value.length() <= 2) {
      return "***";
    }
    return value.substring(0, 1) + "***" + value.substring(value.length() - 1);
  }

  public static String encodeCookieValue(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
