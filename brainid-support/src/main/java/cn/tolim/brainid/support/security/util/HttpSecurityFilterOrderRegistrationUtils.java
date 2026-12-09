package cn.tolim.brainid.support.security.util;

import jakarta.servlet.Filter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

public final class HttpSecurityFilterOrderRegistrationUtils {

  private HttpSecurityFilterOrderRegistrationUtils() {}

  public static void putFilterBefore(
      HttpSecurity http, Filter filter, Class<? extends Filter> beforeFilter) {
    http.addFilterBefore(filter, beforeFilter);
  }

  public static void putFilterAfter(
      HttpSecurity http, Filter filter, Class<? extends Filter> afterFilter) {
    http.addFilterAfter(filter, afterFilter);
  }
}
