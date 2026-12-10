package cn.tolim.brainid.core.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

class ContextServiceTest {

  private ApplicationContext previousContext;

  @BeforeEach
  void bindContext() {
    previousContext = ApplicationContextHelp.getApplicationContext();
    bindSupportProperties(new SupportProperties());
  }

  @AfterEach
  void restoreContext() {
    ApplicationContextHelp.setApplicationContext(previousContext);
  }

  @Test
  void buildsRelativeLoginUrlWhenPortalBaseUrlIsUnset() {
    assertThat(ContextService.getPortalLoginUrl()).isEqualTo("/login");
  }

  @Test
  void buildsAbsoluteLoginUrlWhenPortalBaseUrlIsConfigured() {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setPortalPublicBaseUrl("https://id.example.com");
    bindSupportProperties(properties);

    assertThat(ContextService.getPortalLoginUrl()).isEqualTo("https://id.example.com/login");
  }

  private void bindSupportProperties(SupportProperties properties) {
    ApplicationContext context = mock(ApplicationContext.class);
    when(context.getBean(SupportProperties.class)).thenReturn(properties);
    ApplicationContextHelp.setApplicationContext(context);
  }
}
