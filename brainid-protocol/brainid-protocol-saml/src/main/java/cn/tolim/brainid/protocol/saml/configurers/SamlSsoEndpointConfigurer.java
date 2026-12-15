package cn.tolim.brainid.protocol.saml.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_SSO_PATH;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils;
import cn.tolim.brainid.protocol.saml.SamlAuthnRequestDecoder;
import cn.tolim.brainid.protocol.saml.SamlReplayCache;
import cn.tolim.brainid.protocol.saml.SamlRequestValidator;
import cn.tolim.brainid.protocol.saml.SamlResponseGenerator;
import cn.tolim.brainid.protocol.saml.endpoint.SamlSsoEndpointFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public class SamlSsoEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public SamlSsoEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, SAML_SSO_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, SAML_SSO_PATH));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    SamlReplayCache replayCache = AuthenticationUtils.getBean(httpSecurity, SamlReplayCache.class);
    AuditEventPublish auditEventPublish =
        AuthenticationUtils.getBean(httpSecurity, AuditEventPublish.class);
    SamlSsoEndpointFilter filter =
        new SamlSsoEndpointFilter(
            this.requestMatcher,
            new SamlAuthnRequestDecoder(),
            new SamlRequestValidator(replayCache),
            new SamlResponseGenerator(),
            auditEventPublish);
    httpSecurity.addFilterBefore(postProcess(filter), AuthorizationFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, true);
  }
}
