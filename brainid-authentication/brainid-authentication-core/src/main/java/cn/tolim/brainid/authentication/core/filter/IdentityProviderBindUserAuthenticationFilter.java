package cn.tolim.brainid.authentication.core.filter;

import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000101;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGIN_PATH;

import cn.tolim.brainid.authentication.core.authentication.IdentityProviderBindAuthentication;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderNotBindAuthentication;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.authentication.AbstractAuthenticationProcessingFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;

@Slf4j
public class IdentityProviderBindUserAuthenticationFilter
    extends AbstractAuthenticationProcessingFilter {

  public static final String DEFAULT_FILTER_PROCESSES_URI = LOGIN_PATH + "/idp_bind_user";
  public static final RequestMatcher REQUEST_MATCHER =
      PathPatternRequestMatcher.pathPattern(HttpMethod.POST, DEFAULT_FILTER_PROCESSES_URI);

  @Setter private boolean postOnly = true;

  public static final String USER_BIND_USERNAME_KEY = "username";

  public static final String USER_BIND_PASSWORD_KEY = "password";

  private String usernameParameter = USER_BIND_USERNAME_KEY;

  private String passwordParameter = USER_BIND_PASSWORD_KEY;

  @Override
  public Authentication attemptAuthentication(
      HttpServletRequest request, HttpServletResponse response) throws AuthenticationException {
    if (this.postOnly && !"POST".equals(request.getMethod())) {
      throw new AuthenticationServiceException(
          Messages.get("error.authentication.filter.method_not_supported", request.getMethod()));
    }
    SecurityContext securityContext = SecurityUtils.getSecurityContext();
    Authentication authentication = securityContext.getAuthentication();
    if (!(authentication instanceof IdentityProviderNotBindAuthentication)) {
      return null;
    }
    String username = obtainUsername(request);
    username = (username != null) ? username.trim() : "";
    String password = obtainPassword(request);
    password = (password != null) ? password : "";
    IdentityProviderBindAuthentication identityProviderBindAuthentication =
        new IdentityProviderBindAuthentication(username, password);

    setDetails(request, identityProviderBindAuthentication);
    try {
      return this.getAuthenticationManager().authenticate(identityProviderBindAuthentication);
    } catch (BadCredentialsException e) {
      HttpResponseUtils.flushResponseJson(
          response,
          HttpStatus.BAD_REQUEST.value(),
          ApiRestResult.err().message(e.getMessage()).status(EX000101.getCode()));
    } catch (BrainIdException e) {
      HttpResponseUtils.flushResponseJson(
          response,
          HttpStatus.BAD_REQUEST.value(),
          ApiRestResult.err(e.getMessage(), e.getErrorCode()));
    }

    return null;
  }

  @Nullable
  protected String obtainPassword(HttpServletRequest request) {
    return request.getParameter(this.passwordParameter);
  }

  @Nullable
  protected String obtainUsername(HttpServletRequest request) {
    return request.getParameter(this.usernameParameter);
  }

  public void setUsernameParameter(String usernameParameter) {
    Assert.hasText(usernameParameter, "Username parameter must not be empty or null");
    this.usernameParameter = usernameParameter;
  }

  public void setPasswordParameter(String passwordParameter) {
    Assert.hasText(passwordParameter, "Password parameter must not be empty or null");
    this.passwordParameter = passwordParameter;
  }

  public final String getUsernameParameter() {
    return this.usernameParameter;
  }

  public final String getPasswordParameter() {
    return this.passwordParameter;
  }

  protected void setDetails(
      HttpServletRequest request, IdentityProviderBindAuthentication authRequest) {
    authRequest.setDetails(this.authenticationDetailsSource.buildDetails(request));
  }

  public IdentityProviderBindUserAuthenticationFilter() {
    super(REQUEST_MATCHER);
  }

  public IdentityProviderBindUserAuthenticationFilter(RequestMatcher requestMatcher) {
    super(requestMatcher);
  }
}
