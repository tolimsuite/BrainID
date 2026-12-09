package cn.tolim.brainid.support.context;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class ServletContextService {

  private ServletContextService() {}

  public static HttpServletRequest getRequest() {
    ServletRequestAttributes attributes =
        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
    if (attributes == null) {
      throw new IllegalStateException("No servlet request is bound to the current thread");
    }
    return attributes.getRequest();
  }

  public static HttpServletResponse getResponse() {
    ServletRequestAttributes attributes =
        (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
    if (attributes == null) {
      throw new IllegalStateException("No servlet request is bound to the current thread");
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
}
