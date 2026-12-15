package cn.tolim.brainid.protocol.saml.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_SLO_PATH;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils;
import cn.tolim.brainid.protocol.saml.SamlLogoutMessageDecoder;
import cn.tolim.brainid.protocol.saml.SamlLogoutMessageGenerator;
import cn.tolim.brainid.protocol.saml.SamlReplayCache;
import cn.tolim.brainid.protocol.saml.endpoint.SamlSloEndpointFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public class SamlSloEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public SamlSloEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, SAML_SLO_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, SAML_SLO_PATH));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    SamlReplayCache replayCache = AuthenticationUtils.getBean(httpSecurity, SamlReplayCache.class);
    AuditEventPublish auditEventPublish =
        AuthenticationUtils.getBean(httpSecurity, AuditEventPublish.class);
    SamlSloEndpointFilter filter =
        new SamlSloEndpointFilter(
            this.requestMatcher,
            new SamlLogoutMessageDecoder(replayCache),
            new SamlLogoutMessageGenerator(),
            auditEventPublish);
    httpSecurity.addFilterBefore(postProcess(filter), AuthorizationFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }
}
