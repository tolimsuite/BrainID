package cn.tolim.brainid.protocol.cas.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_PROXY_PATH;

import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.protocol.cas.CasServiceRegistry;
import cn.tolim.brainid.protocol.cas.endpoint.CasProxyEndpointFilter;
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

public class CasProxyEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public CasProxyEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CAS_PROXY_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CAS_PROXY_PATH));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    CasTicketService ticketService =
        AuthenticationUtils.getBean(httpSecurity, CasTicketService.class);
    CasServiceRegistry serviceRegistry =
        AuthenticationUtils.getBean(httpSecurity, CasServiceRegistry.class);
    CasProxyEndpointFilter filter =
        new CasProxyEndpointFilter(this.requestMatcher, ticketService, serviceRegistry);
    httpSecurity.addFilterBefore(postProcess(filter), AuthorizationFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }
}
