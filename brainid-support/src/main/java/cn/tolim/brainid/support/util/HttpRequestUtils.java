package cn.tolim.brainid.support.util;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

public final class HttpRequestUtils {

  private HttpRequestUtils() {}

  public static MultiValueMap<String, String> getQueryParameters(HttpServletRequest request) {
    return getParameters(request);
  }

  public static MultiValueMap<String, String> getFormParameters(HttpServletRequest request) {
    return getParameters(request);
  }

  public static MultiValueMap<String, String> getParameters(HttpServletRequest request) {
    MultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
    for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
      for (String value : entry.getValue()) {
        parameters.add(entry.getKey(), value);
      }
    }
    return parameters;
  }
}
