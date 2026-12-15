package cn.tolim.brainid.protocol.cas.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_LOGOUT_PATH;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.cas.endpoint.CasLogoutEndpointFilter;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public class CasLogoutEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public CasLogoutEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CAS_LOGOUT_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CAS_LOGOUT_PATH));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    AuditEventPublish auditEventPublish =
        AuthenticationUtils.getBean(httpSecurity, AuditEventPublish.class);
    CasLogoutEndpointFilter filter =
        new CasLogoutEndpointFilter(this.requestMatcher, auditEventPublish);
    httpSecurity.addFilterBefore(postProcess(filter), LogoutFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, true);
  }
}
