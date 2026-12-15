package cn.tolim.brainid.protocol.saml.configurers;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_METADATA_PATH;

import cn.tolim.brainid.protocol.core.EndpointMatcher;
import cn.tolim.brainid.protocol.core.configurer.AbstractConfigurer;
import cn.tolim.brainid.protocol.saml.SamlMetadataGenerator;
import cn.tolim.brainid.protocol.saml.endpoint.SamlMetadataEndpointFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

public class SamlMetadataEndpointConfigurer extends AbstractConfigurer {

  private RequestMatcher requestMatcher;

  public SamlMetadataEndpointConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    super(objectPostProcessor);
  }

  @Override
  public void init(HttpSecurity httpSecurity) {
    this.requestMatcher =
        PathPatternRequestMatcher.pathPattern(HttpMethod.GET, SAML_METADATA_PATH);
  }

  @Override
  public void configure(HttpSecurity httpSecurity) {
    SamlMetadataEndpointFilter filter =
        new SamlMetadataEndpointFilter(this.requestMatcher, new SamlMetadataGenerator());
    httpSecurity.addFilterBefore(postProcess(filter), AuthorizationFilter.class);
  }

  @Override
  public EndpointMatcher getEndpointMatcher() {
    return new EndpointMatcher(this.requestMatcher, false);
  }
}
