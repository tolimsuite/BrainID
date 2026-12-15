package cn.tolim.brainid.protocol.cas.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_P3_PROXY_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_P3_SERVICE_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_PROXY_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_SERVICE_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_VALIDATE_PATH;

import cn.tolim.brainid.protocol.cas.CasProxyCallback;
import cn.tolim.brainid.protocol.cas.CasTicketService;
import cn.tolim.brainid.protocol.cas.endpoint.CasServiceValidationEndpointFilter;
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

public class CasServiceValidationEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public CasServiceValidationEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        new OrRequestMatcher(
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CAS_SERVICE_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CAS_SERVICE_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CAS_P3_SERVICE_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CAS_P3_SERVICE_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CAS_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CAS_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CAS_PROXY_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CAS_PROXY_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.GET, CAS_P3_PROXY_VALIDATE_PATH),
            PathPatternRequestMatcher.pathPattern(HttpMethod.POST, CAS_P3_PROXY_VALIDATE_PATH));
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    CasTicketService ticketService =
        AuthenticationUtils.getBean(httpSecurity, CasTicketService.class);
    CasProxyCallback proxyCallback =
        AuthenticationUtils.getBean(httpSecurity, CasProxyCallback.class);
    CasServiceValidationEndpointFilter filter =
        new CasServiceValidationEndpointFilter(this.requestMatcher, ticketService, proxyCallback);
    httpSecurity.addFilterBefore(postProcess(filter), AuthorizationFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }
}
