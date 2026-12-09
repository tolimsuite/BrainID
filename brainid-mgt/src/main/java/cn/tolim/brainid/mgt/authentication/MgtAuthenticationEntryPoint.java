package cn.tolim.brainid.mgt.authentication;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.web.AbstractAuthenticationEntryPoint;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;

public class MgtAuthenticationEntryPoint extends AbstractAuthenticationEntryPoint {

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws ServletException, IOException {
    super.commence(request, response, authException);
    ApiRestResult<Object> result =
        ApiRestResult.builder()
            .status(String.valueOf(UNAUTHORIZED.value()))
            .message(UNAUTHORIZED.getReasonPhrase())
            .build();
    HttpResponseUtils.flushResponseJson(response, UNAUTHORIZED.value(), result);
  }

  public MgtAuthenticationEntryPoint(UserAgentParser userAgentParser) {
    super(userAgentParser);
  }
}
