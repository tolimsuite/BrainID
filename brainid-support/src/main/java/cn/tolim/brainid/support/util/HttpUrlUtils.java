package cn.tolim.brainid.support.util;

import java.util.Map;
import lombok.NonNull;
import org.apache.commons.collections4.MapUtils;

public class HttpUrlUtils {

  public static String integrate(@NonNull String basicUrl, Map<String, String> parameters) {
    StringBuilder url = new StringBuilder(basicUrl).append("?");
    if (MapUtils.isNotEmpty(parameters)) {
      parameters.forEach((key, value) -> url.append("&").append(key).append("=").append(value));
    }
    url.deleteCharAt(url.indexOf("?&") + 1);
    return url.toString();
  }

  public static String format(String url) {
    return url.replaceAll("(?<!(http:|https:))/+", "/");
  }
}
