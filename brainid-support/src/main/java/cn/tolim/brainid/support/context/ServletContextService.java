package cn.tolim.brainid.support.context;

import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class ServletContextService {

  private ServletContextService() {}

  public static HttpServletRequest getRequest() {
    ServletRequestAttributes attributes =
        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
    if (attributes == null) {
      throw new IllegalStateException(Messages.get("error.support.web.no_request"));
    }
    return attributes.getRequest();
  }

  public static HttpServletResponse getResponse() {
    ServletRequestAttributes attributes =
        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
    if (attributes == null) {
      throw new IllegalStateException(Messages.get("error.support.web.no_request"));
    }
    return attributes.getResponse();
  }

  public static HttpSession getSession() {
    return getRequest().getSession();
  }

  public static HttpSession getSession(boolean create) {
    return getRequest().getSession(create);
  }

  public static String getParameter(String name) {
    return getRequest().getParameter(name);
  }

  public static Object getAttribute(String name) {
    return getSession().getAttribute(name);
  }

  public static void setAttribute(String name, Object value) {
    getSession().setAttribute(name, value);
  }

  public static void removeAttribute(String name) {
    getSession().removeAttribute(name);
  }

  public static boolean isHtmlRequest(HttpServletRequest request) {
    String accept = request.getHeader(HttpHeaders.ACCEPT);
    if (!StringUtils.hasText(accept)) {
      return false;
    }
    try {
      List<MediaType> mediaTypes = MediaType.parseMediaTypes(accept);
      MediaType selected = null;
      for (MediaType mediaType : mediaTypes) {
        if (!mediaType.isConcrete()) {
          continue;
        }
        if (selected == null || mediaType.getQualityValue() > selected.getQualityValue()) {
          selected = mediaType;
        }
      }
      return selected != null && selected.includes(MediaType.TEXT_HTML);
    } catch (InvalidMediaTypeException exception) {
      return false;
    }
  }
}
