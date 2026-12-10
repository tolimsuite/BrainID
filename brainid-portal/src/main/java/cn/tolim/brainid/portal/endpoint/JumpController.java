package cn.tolim.brainid.portal.endpoint;

import static cn.tolim.brainid.portal.constant.PortalConstants.JUMP_PATH;
import static cn.tolim.brainid.portal.constant.PortalConstants.SAVED_REDIRECT;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Hidden
@Controller
@RequestMapping(JUMP_PATH)
@AllArgsConstructor
public class JumpController {

  @GetMapping
  public void jump(HttpServletRequest request, HttpServletResponse response) throws IOException {
    String target = resolveTarget(readSavedRedirect(request));
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.sendRedirect(HttpUrlUtils.format(target));
  }

  private String readSavedRedirect(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session == null) {
      return null;
    }
    Object saved = session.getAttribute(SAVED_REDIRECT);
    session.removeAttribute(SAVED_REDIRECT);
    return saved instanceof String value ? value : null;
  }

  String resolveTarget(String redirectUri) {
    if (isSafeRedirect(redirectUri)) {
      return redirectUri;
    }
    String configured = supportProperties.getSecurity().getJump().getDefaultRedirectUrl();
    if (StringUtils.isNotBlank(configured)) {
      return configured;
    }
    return StringUtils.defaultIfBlank(supportProperties.getServer().getPortalPublicBaseUrl(), "/");
  }

  static boolean isSafeRedirect(String redirectUri) {
    if (StringUtils.isBlank(redirectUri)) {
      return false;
    }
    if (redirectUri.startsWith("/") && !redirectUri.startsWith("//")) {
      return true;
    }
    try {
      URI uri = URI.create(redirectUri);
      String scheme = uri.getScheme();
      return uri.isAbsolute()
          && uri.getHost() != null
          && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private final SupportProperties supportProperties;
}
