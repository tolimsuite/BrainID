package cn.tolim.brainid.protocol.saml.endpoint;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.SamlMetadataGenerator;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.jspecify.annotations.NonNull;
import org.springframework.http.MediaType;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;
import org.springframework.web.filter.OncePerRequestFilter;

public final class SamlMetadataEndpointFilter extends OncePerRequestFilter {

  private final RequestMatcher requestMatcher;
  private final SamlMetadataGenerator metadataGenerator;

  public SamlMetadataEndpointFilter(
      RequestMatcher requestMatcher, SamlMetadataGenerator metadataGenerator) {
    Assert.notNull(requestMatcher, "requestMatcher must not be null");
    Assert.notNull(metadataGenerator, "metadataGenerator must not be null");
    this.requestMatcher = requestMatcher;
    this.metadataGenerator = metadataGenerator;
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
    String metadata = this.metadataGenerator.generate(config);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType("application/samlmetadata+xml");
    response.getWriter().write(metadata);
  }
}
