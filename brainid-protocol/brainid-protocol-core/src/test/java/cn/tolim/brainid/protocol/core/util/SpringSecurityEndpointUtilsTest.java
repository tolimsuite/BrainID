package cn.tolim.brainid.protocol.core.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.Filter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.web.SecurityFilterChain;

class SpringSecurityEndpointUtilsTest {

  @Test
  void findsEndpointByType() {
    Filter endpoint = mock(Filter.class);
    SecurityFilterChain filterChain = mock(SecurityFilterChain.class);
    when(filterChain.getFilters()).thenReturn(List.of(endpoint));
    SpringSecurityEndpointUtils<Class<? extends Filter>> utils =
        new SpringSecurityEndpointUtils<>(Filter.class);

    assertThat(utils.findEndpoint(filterChain)).isSameAs(endpoint);
  }

  @Test
  void returnsNullWhenEndpointIsMissing() {
    SecurityFilterChain filterChain = mock(SecurityFilterChain.class);
    when(filterChain.getFilters()).thenReturn(List.of());
    SpringSecurityEndpointUtils<Class<? extends Filter>> utils =
        new SpringSecurityEndpointUtils<>(Filter.class);

    assertThat(utils.findEndpoint(filterChain)).isNull();
  }
}
