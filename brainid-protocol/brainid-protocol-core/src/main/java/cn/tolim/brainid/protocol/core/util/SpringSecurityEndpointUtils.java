package cn.tolim.brainid.protocol.core.util;

import java.util.Optional;
import org.springframework.security.web.SecurityFilterChain;

public final class SpringSecurityEndpointUtils<T> {

  private final T oauth2EndpointFilter;

  public SpringSecurityEndpointUtils(T oauth2EndpointFilter) {
    this.oauth2EndpointFilter = oauth2EndpointFilter;
  }

  public Object findEndpoint(SecurityFilterChain filterChain) {
    Optional<?> oAuth2EndpointFilterOptional =
        filterChain.getFilters().stream()
            .filter(((Class<?>) oauth2EndpointFilter)::isInstance)
            .map(((Class<?>) oauth2EndpointFilter)::cast)
            .findAny();
    return oAuth2EndpointFilterOptional.orElse(null);
  }
}
