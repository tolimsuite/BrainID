package cn.tolim.brainid.auth.authentication;

import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.web.AbstractAuthenticationEntryPoint;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;

public class SsoAuthenticationEntryPoint extends AbstractAuthenticationEntryPoint {

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException, ServletException {
    super.commence(request, response, authException);

    boolean isHtmlRequest = isHtmlRequest(request);

    if (!isHtmlRequest) {
      ApiRestResult<Object> result =
          ApiRestResult.builder()
              .status(String.valueOf(UNAUTHORIZED.value()))
              .message(UNAUTHORIZED.getReasonPhrase())
              .build();
      HttpResponseUtils.flushResponseJson(response, UNAUTHORIZED.value(), result);
    } else {
      response.sendRedirect(ContextService.getAuthLoginUrl());
    }
  }

  public SsoAuthenticationEntryPoint(UserAgentParser userAgentParser) {
    super(userAgentParser);
  }
}
