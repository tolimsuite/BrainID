package cn.tolim.brainid.support.security.authentication;

import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.exception.enums.ExceptionStatus;
import cn.tolim.brainid.support.request.ParameterRequestWrapper;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.constant.SecurityConstants;
import cn.tolim.brainid.support.util.AesUtils;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

public class LoginPasswordDecryptingFilter extends OncePerRequestFilter {

  private static final RequestMatcher LOGIN_REQUEST =
      PathPatternRequestMatcher.pathPattern(HttpMethod.POST, SecurityConstants.FORM_LOGIN);

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !LOGIN_REQUEST.matches(request);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    String submittedPassword = request.getParameter("password");
    if (!StringUtils.hasText(submittedPassword)) {
      filterChain.doFilter(request, response);
      return;
    }

    HttpSession session = request.getSession(false);
    String secret =
        session == null ? null : (String) session.getAttribute(SecretType.LOGIN.getKey());
    String password;
    try {
      password = AesUtils.decrypt(submittedPassword, secret);
    } catch (Exception exception) {
      ApiRestResult<Void> result =
          ApiRestResult.<Void>builder()
              .status(ExceptionStatus.EX900005.getCode())
              .message(ExceptionStatus.EX900005.getMessage())
              .build();
      HttpResponseUtils.flushResponseJson(response, HttpStatus.BAD_REQUEST.value(), result);
      return;
    }
    filterChain.doFilter(
        new ParameterRequestWrapper(request, Map.of("password", password)), response);
  }
}
