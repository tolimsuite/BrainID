package cn.tolim.brainid.core.security.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ContentSecurityPolicyFilterTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);

  private final ContentSecurityPolicyFilter filter =
      new ContentSecurityPolicyFilter(settingRepository);

  @Test
  void addsTheConfiguredPolicyToHtmlDocuments() throws Exception {
    when(settingRepository.findByNameIn(anyList())).thenReturn(List.of());
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/account");
    request.addHeader("Accept", "text/html,application/xhtml+xml,*/*;q=0.8");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getHeader("Content-Security-Policy"))
        .contains("img-src 'self'")
        .contains("script-src 'self' 'unsafe-inline'");
  }

  @Test
  void leavesApiResponsesToTheSecurityFilterChain() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/apis/brainid.tolim.cn/v1/session/current_user");
    request.addHeader("Accept", "text/html");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getHeader("Content-Security-Policy")).isNull();
  }

  @Test
  void skipsStaticAssetsThatAreNotHtmlDocuments() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/umi.js");
    request.addHeader("Accept", "text/javascript,*/*;q=0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getHeader("Content-Security-Policy")).isNull();
  }
}
