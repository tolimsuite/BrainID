package cn.tolim.brainid.protocol.jwt.endpoint;

import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.*;
import static cn.tolim.brainid.protocol.jwt.endpoint.JwtAuthenticationEndpointUtils.throwError;

import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.protocol.jwt.authentication.JwtAuthenticationFailureHandler;
import cn.tolim.brainid.protocol.jwt.authentication.JwtAuthenticationToken;
import cn.tolim.brainid.protocol.jwt.endpoint.authentication.JwtRequestAuthenticationTokenConverter;
import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import cn.tolim.brainid.protocol.jwt.exception.JwtError;
import cn.tolim.brainid.protocol.jwt.exception.JwtErrorCodes;
import cn.tolim.brainid.protocol.jwt.token.IdToken;
import cn.tolim.brainid.support.exception.TemplateNotExistException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import freemarker.cache.ClassTemplateLoader;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AuthenticationDetailsSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;

public final class JwtLoginAuthenticationEndpointFilter extends OncePerRequestFilter {

  private AuthenticationConverter authenticationConverter;

  private AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource =
      new WebAuthenticationDetailsSource();

  private final AuthenticationManager authenticationManager;

  private final RequestMatcher authorizationEndpointMatcher;

  private AuthenticationSuccessHandler authenticationSuccessHandler =
      this::sendAuthorizationResponse;

  private AuthenticationFailureHandler authenticationFailureHandler =
      new JwtAuthenticationFailureHandler();

  private SessionAuthenticationStrategy sessionAuthenticationStrategy =
      (authentication, request, response) -> {};

  public void setAuthenticationDetailsSource(
      AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource) {
    Assert.notNull(authenticationDetailsSource, "authenticationDetailsSource cannot be null");
    this.authenticationDetailsSource = authenticationDetailsSource;
  }

  public void setAuthenticationConverter(AuthenticationConverter authenticationConverter) {
    Assert.notNull(authenticationConverter, "authenticationConverter cannot be null");
    this.authenticationConverter = authenticationConverter;
  }

  public void setAuthenticationSuccessHandler(
      AuthenticationSuccessHandler authenticationSuccessHandler) {
    Assert.notNull(authenticationSuccessHandler, "authenticationSuccessHandler cannot be null");
    this.authenticationSuccessHandler = authenticationSuccessHandler;
  }

  public void setAuthenticationFailureHandler(
      AuthenticationFailureHandler authenticationFailureHandler) {
    Assert.notNull(authenticationFailureHandler, "authenticationFailureHandler cannot be null");
    this.authenticationFailureHandler = authenticationFailureHandler;
  }

  public void setSessionAuthenticationStrategy(
      SessionAuthenticationStrategy sessionAuthenticationStrategy) {
    Assert.notNull(sessionAuthenticationStrategy, "sessionAuthenticationStrategy cannot be null");
    this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
  }

  public JwtLoginAuthenticationEndpointFilter(
      RequestMatcher requestMatcher, AuthenticationManager authenticationManager) {
    Assert.notNull(authenticationManager, "authenticationManager cannot be null");
    Assert.notNull(requestMatcher, "requestMatcher cannot be empty");
    this.authenticationManager = authenticationManager;
    this.authorizationEndpointMatcher = requestMatcher;
    this.authenticationConverter = new JwtRequestAuthenticationTokenConverter();
    configFreemarkerTemplate();
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    if (!this.authorizationEndpointMatcher.matches(request)) {
      filterChain.doFilter(request, response);
      return;
    }
    try {
      Authentication authentication = authenticationConverter.convert(request);

      if (authentication instanceof AbstractAuthenticationToken token) {
        Object details = this.authenticationDetailsSource.buildDetails(request);
        token.setDetails(details);
        if (details instanceof WebAuthenticationDetails webAuthenticationDetails) {
          webAuthenticationDetails.setAuthenticationProvider(AuthenticationProvider.JWT);
        }
      }

      Authentication authenticationResult = this.authenticationManager.authenticate(authentication);

      if (!authenticationResult.isAuthenticated()) {

        filterChain.doFilter(request, response);
        return;
      }
      this.sessionAuthenticationStrategy.onAuthentication(authenticationResult, request, response);
      this.authenticationSuccessHandler.onAuthenticationSuccess(
          request, response, authenticationResult);
    } catch (JwtAuthenticationException ex) {
      if (this.logger.isTraceEnabled()) {
        this.logger.trace(
            Messages.get("log.protocol.authorization_request_failed", ex.getError()), ex);
      }
      this.authenticationFailureHandler.onAuthenticationFailure(request, response, ex);
    } catch (AuthenticationException ex) {
      this.authenticationFailureHandler.onAuthenticationFailure(
          request,
          response,
          new JwtAuthenticationException(
              new JwtError(
                  JwtErrorCodes.SERVER_ERROR,
                  Messages.get("error.protocol.jwt.authentication_failed"),
                  JWT_ERROR_URI)));
    }
  }

  private void sendAuthorizationResponse(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication) {

    JwtAuthenticationToken authenticationToken = (JwtAuthenticationToken) authentication;
    JwtProtocolConfig config = authenticationToken.getConfig();
    IdToken idToken = authenticationToken.getIdToken();
    String targetUri =
        Objects.toString(authenticationToken.getTargetUrl(), config.getTargetLinkUrl());
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.TEXT_HTML_VALUE);
    try {
      Template template = freemarkerTemplateConfiguration.getTemplate("jwt_redirect.ftlh");
      Map<String, Object> data = new HashMap<>(16);
      data.put(NONCE, UUID.randomUUID().toString());
      data.put(URL, config.getRedirectUrl());
      data.put(BINDING_TYPE, config.getBindingType().getHttpMethod());
      data.put(ID_TOKEN, idToken.getTokenValue());
      data.put(TARGET_URL, targetUri);
      template.process(data, response.getWriter());
    } catch (TemplateException | IOException e) {
      logger.error(Messages.get("log.protocol.template_processing_failed"), e);
      JwtError error =
          new JwtError(
              JwtErrorCodes.SERVER_ERROR,
              Messages.get("error.protocol.jwt.authorization_response_failed"),
              JWT_ERROR_URI);
      throwError(error);
    }
  }

  private void configFreemarkerTemplate() {
    try {

      freemarkerTemplateConfiguration.setTemplateLoader(
          new ClassTemplateLoader(this.getClass(), "/template/"));

      freemarkerTemplateConfiguration.setDefaultEncoding(StandardCharsets.UTF_8.name());

      freemarkerTemplateConfiguration.setLocale(Locale.ENGLISH);
    } catch (Exception exception) {
      throw new TemplateNotExistException(exception);
    }
  }

  private final Configuration freemarkerTemplateConfiguration =
      new Configuration(Configuration.DEFAULT_INCOMPATIBLE_IMPROVEMENTS);
}
