package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Optional;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public class HttpResponseUtils {

  private static final Logger LOGGER = LoggerFactory.getLogger(HttpResponseUtils.class);
  private static final String NULL = "null";

  public static void flushResponse(HttpServletResponse response, String responseContent) {
    try {
      response.setCharacterEncoding("UTF-8");

      response.setHeader("Cache-Control", "no-cache");
      response.setContentType("text/html;charset=UTF-8");
      PrintWriter writer = response.getWriter();
      if (StringUtils.isNoneBlank(responseContent)) {
        writer.write(responseContent);
      } else {
        writer.write("");
      }
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  public static void flushResponseJson(HttpServletResponse response, int status, Object data) {
    try {
      response.setCharacterEncoding("UTF-8");

      response.setHeader("Cache-Control", "no-cache");
      response.setContentType("application/json;charset=UTF-8");
      response.setStatus(status);
      PrintWriter writer = response.getWriter();
      if (ObjectUtils.isNotEmpty(data)) {
        writer.write(JsonUtils.writeValueAsString(data));
      } else {
        writer.write("");
      }
    } catch (IOException e) {
      LOGGER.error(Messages.get("log.support.http.write_response_failed"), e);
    }
  }

  public static <X> ResponseEntity<X> wrapOrNotFound(Optional<X> maybeResponse) {
    return wrapOrNotFound(maybeResponse, null);
  }

  public static <X> ResponseEntity<X> wrapOrNotFound(
      Optional<X> maybeResponse, HttpHeaders header) {
    return maybeResponse
        .map(response -> ResponseEntity.ok().headers(header).body(response))
        .orElse(new ResponseEntity<>(HttpStatus.NOT_FOUND));
  }
}
