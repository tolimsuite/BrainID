package cn.tolim.brainid.protocol.jwt.authentication;

import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;

import cn.tolim.brainid.protocol.jwt.endpoint.http.converter.JwtErrorHttpMessageConverter;
import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import cn.tolim.brainid.protocol.jwt.exception.JwtError;
import cn.tolim.brainid.protocol.jwt.exception.JwtErrorCodes;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

public class JwtAuthenticationFailureHandler implements AuthenticationFailureHandler {

  @Override
  public void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException, ServletException {
    if (exception instanceof JwtAuthenticationException) {
      ServletServerHttpResponse httpResponse = new ServletServerHttpResponse(response);
      JwtError error = ((JwtAuthenticationException) exception).getError();
      boolean isHtmlRequest = isHtmlRequest(request);

      if (!isHtmlRequest) {
        httpResponse.setStatusCode(HttpStatus.BAD_REQUEST);
        if (error.getErrorCode().equals(JwtErrorCodes.SERVER_ERROR)) {
          httpResponse.setStatusCode(HttpStatus.INTERNAL_SERVER_ERROR);
        }
        errorHttpResponseConverter.write(error, null, httpResponse);
        return;
      }

      response.sendError(HttpStatus.BAD_REQUEST.value(), error.toString());
    }
  }

  private final HttpMessageConverter<JwtError> errorHttpResponseConverter =
      new JwtErrorHttpMessageConverter();
}
