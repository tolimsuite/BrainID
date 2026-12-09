package cn.tolim.brainid.protocol.core;

import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.savedredirect.HttpSessionRedirectCache;
import cn.tolim.brainid.support.security.savedredirect.RedirectCache;
import cn.tolim.brainid.support.security.web.AbstractAuthenticationEntryPoint;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.security.core.AuthenticationException;

public class UnauthorizedAuthenticationEntryPoint extends AbstractAuthenticationEntryPoint {
  private final RedirectCache redirectCache = new HttpSessionRedirectCache();

  public UnauthorizedAuthenticationEntryPoint(UserAgentParser userAgentParser) {
    super(userAgentParser);
  }

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException {

    redirectCache.saveRedirect(request, response, RedirectCache.RedirectType.REQUEST);
    boolean isHtmlRequest = isHtmlRequest(request);
    if (isHtmlRequest) {
      response.sendRedirect(ContextService.getPortalLoginUrl());
      return;
    }

    ApiRestResult<Object> result =
        ApiRestResult.builder()
            .status(String.valueOf(UNAUTHORIZED.value()))
            .message(Objects.toString(authException.getMessage(), UNAUTHORIZED.getReasonPhrase()))
            .build();
    HttpResponseUtils.flushResponseJson(response, UNAUTHORIZED.value(), result);
  }
}
