package cn.tolim.brainid.protocol.saml.endpoint;

import static cn.tolim.brainid.audit.event.type.EventType.APP_SSO;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.saml.SamlAuthnRequest;
import cn.tolim.brainid.protocol.saml.SamlAuthnRequestDecoder;
import cn.tolim.brainid.protocol.saml.SamlRequestValidator;
import cn.tolim.brainid.protocol.saml.SamlResponse;
import cn.tolim.brainid.protocol.saml.SamlResponseGenerator;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.exception.TemplateNotExistException;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

public final class SamlSsoEndpointFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(SamlSsoEndpointFilter.class);

  private final RequestMatcher requestMatcher;
  private final SamlAuthnRequestDecoder decoder;
  private final SamlRequestValidator validator;
  private final SamlResponseGenerator responseGenerator;
  private final AuditEventPublish auditEventPublish;

  public SamlSsoEndpointFilter(
      RequestMatcher requestMatcher,
      SamlAuthnRequestDecoder decoder,
      SamlRequestValidator validator,
      SamlResponseGenerator responseGenerator,
      AuditEventPublish auditEventPublish) {
    Assert.notNull(requestMatcher, "requestMatcher must not be null");
    Assert.notNull(decoder, "decoder must not be null");
    Assert.notNull(validator, "validator must not be null");
    Assert.notNull(responseGenerator, "responseGenerator must not be null");
    Assert.notNull(auditEventPublish, "auditEventPublish must not be null");
    this.requestMatcher = requestMatcher;
    this.decoder = decoder;
    this.validator = validator;
    this.responseGenerator = responseGenerator;
    this.auditEventPublish = auditEventPublish;
    configFreemarkerTemplate();
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    if (!this.requestMatcher.matches(request)) {
      filterChain.doFilter(request, response);
      return;
    }
    SamlProtocolConfig config = SamlEndpointSupport.currentConfig();
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    try {
      boolean idpInitiated =
          "GET".equals(request.getMethod()) && !StringUtils.hasText(request.getParameter("SAMLRequest"));
      SamlAuthnRequest authnRequest;
      if (idpInitiated) {
        authnRequest =
            SamlAuthnRequest.builder().relayState(request.getParameter("RelayState")).build();
      } else {
        authnRequest = this.decoder.decode(request, config);
        this.validator.validate(authnRequest, config);
      }
      if (authentication == null || !(authentication.getPrincipal() instanceof UserDetails user)) {
        response.sendError(
            HttpServletResponse.SC_UNAUTHORIZED, Messages.get("error.protocol.saml.unauthorized"));
        return;
      }
      SamlResponse samlResponse =
          this.responseGenerator.generate(
              config,
              user,
              authnRequest,
              CryptoFacade.sha256Hex(request.getSession().getId()));
      this.auditEventPublish.publish(
          APP_SSO,
          authentication,
          EventStatus.SUCCESS,
          List.of(
              Target.builder()
                  .id(config.getAppId())
                  .type(TargetType.APPLICATION)
                  .name(config.getAppName())
                  .build()));
      sendPostResponse(response, samlResponse);
    } catch (SamlAuthenticationException ex) {
      logger.info(
          Messages.get("log.protocol.saml.authn_request_failed", ex.getCode(), ex.getMessage()));
      if (authentication != null && authentication.getPrincipal() instanceof UserDetails) {
        this.auditEventPublish.publish(
            APP_SSO,
            authentication,
            EventStatus.FAIL,
            List.of(
                Target.builder()
                    .id(config.getAppId())
                    .type(TargetType.APPLICATION)
                    .name(config.getAppName())
                    .build()));
      }
      response.sendError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
    }
  }

  private void sendPostResponse(HttpServletResponse response, SamlResponse samlResponse) {
    try {
      response.setCharacterEncoding(StandardCharsets.UTF_8.name());
      response.setContentType(MediaType.TEXT_HTML_VALUE);
      Template template = freemarkerTemplateConfiguration.getTemplate("saml_post_redirect.ftlh");
      Map<String, Object> data = new HashMap<>(16);
      data.put("nonce", UUID.randomUUID().toString());
      data.put("acsUrl", samlResponse.acsUrl());
      data.put("samlResponse", samlResponse.samlResponseBase64());
      data.put("relayState", samlResponse.relayState());
      template.process(data, response.getWriter());
    } catch (TemplateException | IOException e) {
      throw new IllegalStateException(
          Messages.get("error.protocol.saml.response_generation_failed"), e);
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
