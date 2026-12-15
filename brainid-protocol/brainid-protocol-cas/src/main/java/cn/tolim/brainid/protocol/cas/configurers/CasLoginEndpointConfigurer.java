package cn.tolim.brainid.protocol.cas.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_LOGIN_PATH;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.protocol.cas.endpoint.CasLoginEndpointFilter;
import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.core.configurer.AuthenticationUtils;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public class CasLoginEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public CasLoginEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CAS_LOGIN_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CAS_LOGIN_PATH));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    CasTicketService ticketService =
        AuthenticationUtils.getBean(httpSecurity, CasTicketService.class);
    AuditEventPublish auditEventPublish =
        AuthenticationUtils.getBean(httpSecurity, AuditEventPublish.class);
    CasLoginEndpointFilter filter =
        new CasLoginEndpointFilter(this.requestMatcher, ticketService, auditEventPublish);
    httpSecurity.addFilterBefore(postProcess(filter), AuthorizationFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, true);
  }
}
