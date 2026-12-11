package cn.tolim.brainid.protocol.form.endpoint;

import static cn.tolim.brainid.protocol.form.constant.FormProtocolConstants.*;
import static cn.tolim.brainid.protocol.form.exception.FormErrorCodes.SERVER_ERROR;
import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;

import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.protocol.form.authentication.FormAuthenticationToken;
import cn.tolim.brainid.protocol.form.endpoint.authentication.FormAuthenticationTokenConverter;
import cn.tolim.brainid.protocol.form.endpoint.response.http.converter.FormErrorHttpMessageConverter;
import cn.tolim.brainid.protocol.form.exception.FormAuthenticationException;
import cn.tolim.brainid.protocol.form.exception.FormError;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;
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

public final class FormAuthenticationEndpointFilter extends OncePerRequestFilter {

  private AuthenticationConverter authenticationConverter;

  private AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource =
      new WebAuthenticationDetailsSource();

  private final AuthenticationManager authenticationManager;

  private final HttpMessageConverter<FormError> errorHttpResponseConverter =
      new FormErrorHttpMessageConverter();

  private final RequestMatcher authorizationEndpointMatcher;

  private AuthenticationSuccessHandler authenticationSuccessHandler =
      this::sendAuthorizationResponse;

  private AuthenticationFailureHandler authenticationFailureHandler = this::sendErrorResponse;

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

  public FormAuthenticationEndpointFilter(
      RequestMatcher requestMatcher, AuthenticationManager authenticationManager) {
    Assert.notNull(authenticationManager, "authenticationManager cannot be null");
    Assert.notNull(requestMatcher, "requestMatcher cannot be empty");
    this.authenticationManager = authenticationManager;
    this.authorizationEndpointMatcher = requestMatcher;
    this.authenticationConverter = new FormAuthenticationTokenConverter();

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
          webAuthenticationDetails.setAuthenticationProvider(AuthenticationProvider.FORM);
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
    } catch (FormAuthenticationException ex) {
      if (this.logger.isTraceEnabled()) {
        this.logger.trace(
            Messages.get("log.protocol.authorization_request_failed", ex.getError()), ex);
      }
      this.authenticationFailureHandler.onAuthenticationFailure(request, response, ex);
    } catch (AuthenticationException ex) {
      this.authenticationFailureHandler.onAuthenticationFailure(
          request,
          response,
          new FormAuthenticationException(
              new FormError(
                  SERVER_ERROR,
                  Messages.get("error.protocol.form.authentication_failed"),
                  FORM_ERROR_URI)));
    }
  }

  private void sendAuthorizationResponse(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
    FormAuthenticationToken authenticationToken = (FormAuthenticationToken) authentication;
    FormProtocolConfig config = authenticationToken.getConfig();
    try {
      response.setCharacterEncoding(StandardCharsets.UTF_8.name());
      response.setContentType(MediaType.TEXT_HTML_VALUE);
      Template template = freemarkerTemplateConfiguration.getTemplate("form_redirect.ftlh");
      Map<String, Object> data = new HashMap<>(16);
      data.put(NONCE, UUID.randomUUID().toString());
      data.put(LOGIN_URL, config.getLoginUrl());
      data.put(SUBMIT_TYPE, config.getSubmitType());
      data.put(USERNAME_FIELD, config.getUsernameField());
      data.put(PASSWORD_FIELD, config.getPasswordField());
      data.put(APP_ACCOUNT_USERNAME, authenticationToken.getAccountUsername());
      data.put(APP_ACCOUNT_PASSWORD, authenticationToken.getAccountCredential());
      List<AppFormConfigEntity.OtherField> otherField = config.getOtherField();
      data.put(OTHER_FIELDS, otherField);
      template.process(data, response.getWriter());
    } catch (TemplateException | IOException e) {
      logger.error(Messages.get("log.protocol.template_processing_failed"), e);
      FormError error =
          new FormError(
              SERVER_ERROR,
              Messages.get("error.protocol.form.authorization_response_failed"),
              FORM_ERROR_URI);
      throw new FormAuthenticationException(error);
    }
  }

  private void sendErrorResponse(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    if (exception instanceof FormAuthenticationException) {
      FormError error = ((FormAuthenticationException) exception).getError();
      boolean isHtmlRequest = isHtmlRequest(request);

      if (!isHtmlRequest) {
        ServletServerHttpResponse httpResponse = new ServletServerHttpResponse(response);
        errorHttpResponseConverter.write(error, null, httpResponse);
        return;
      }

      response.sendError(HttpStatus.BAD_REQUEST.value(), error.toString());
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
