package cn.tolim.brainid.core.security.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.setting.SecuritySettingConstants;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.context.scope.refresh.RefreshScopeRefreshedEvent;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

class SessionValidityFilterTest {

  @Test
  void appliesConfiguredValidityToExistingSession() throws Exception {
    SettingRepository repository = mock(SettingRepository.class);
    when(repository.findByName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME))
        .thenReturn(
            new SettingEntity()
                .setName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME)
                .setValue("900"));
    SessionValidityFilter filter = new SessionValidityFilter(repository);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = new MockHttpSession();
    session.setMaxInactiveInterval(1800);
    request.setSession(session);

    filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

    assertThat(session.getMaxInactiveInterval()).isEqualTo(900);
  }

  @Test
  void refreshesConfiguredValidityOnSecurityChainRefresh() throws Exception {
    SettingRepository repository = mock(SettingRepository.class);
    when(repository.findByName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME))
        .thenReturn(
            new SettingEntity()
                .setName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME)
                .setValue("600"))
        .thenReturn(
            new SettingEntity()
                .setName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME)
                .setValue("1200"));
    SessionValidityFilter filter = new SessionValidityFilter(repository);
    filter.onApplicationEvent(new RefreshScopeRefreshedEvent("defaultSecurityFilterChain"));
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = new MockHttpSession();
    session.setMaxInactiveInterval(600);
    request.setSession(session);

    filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

    assertThat(session.getMaxInactiveInterval()).isEqualTo(1200);
  }
}
