package cn.tolim.brainid.support.security.web;

import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

public abstract class AbstractAuthenticationEntryPoint implements AuthenticationEntryPoint {

  private final UserAgentParser userAgentParser;

  protected AbstractAuthenticationEntryPoint(UserAgentParser userAgentParser) {
    this.userAgentParser = userAgentParser;
  }

  public UserAgentParser getUserAgentParser() {
    return userAgentParser;
  }

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException, ServletException {}
}
