package cn.tolim.brainid.openapi.authorization;

import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.support.security.web.AbstractAuthenticationEntryPoint;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;

public final class AccessTokenAuthenticationEntryPoint extends AbstractAuthenticationEntryPoint {

  public AccessTokenAuthenticationEntryPoint(UserAgentParser userAgentParser) {
    super(userAgentParser);
  }

  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse httpServletResponse,
      AuthenticationException authException)
      throws ServletException, IOException {
    super.commence(request, httpServletResponse, authException);
    Response response = new Response();
    response.setCode(OpenApiStatus.INVALID_ACCESS_TOKEN.getCode());
    response.setMsg(OpenApiStatus.INVALID_ACCESS_TOKEN.getDesc());
    HttpResponseUtils.flushResponseJson(
        httpServletResponse, HttpStatus.UNAUTHORIZED.value(), response);
  }

  @Data
  public static class Response {

    @JsonProperty(value = "code")
    @Schema(name = "code")
    private String code;

    @JsonProperty(value = "msg")
    @Schema(name = "msg")
    private String msg;
  }
}
