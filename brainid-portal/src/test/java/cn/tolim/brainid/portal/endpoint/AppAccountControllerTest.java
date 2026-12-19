package cn.tolim.brainid.portal.endpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.portal.service.AppAccountService;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

class AppAccountControllerTest {

  private final AppAccountService appAccountService = mock(AppAccountService.class);

  private final AppAccountController controller = new AppAccountController(appAccountService);

  @Test
  void defaultAccountChangesAreNotRestrictedToAdministrators() throws NoSuchMethodException {
    Method activate =
        AppAccountController.class.getMethod("updateAppAccountSetDefault", String.class);
    Method deactivate =
        AppAccountController.class.getMethod("updateAppAccountUnsetDefault", String.class);

    assertThat(activate.isAnnotationPresent(PreAuthorize.class)).isFalse();
    assertThat(deactivate.isAnnotationPresent(PreAuthorize.class)).isFalse();
  }

  @Test
  void activateDefaultDelegatesToCurrentUsersAccountService() {
    when(appAccountService.updateAppAccountDefault("account-1", true)).thenReturn(true);

    assertThat(controller.updateAppAccountSetDefault("account-1").getResult()).isTrue();
    verify(appAccountService).updateAppAccountDefault("account-1", true);
  }

  @Test
  void deactivateDefaultDelegatesToCurrentUsersAccountService() {
    when(appAccountService.updateAppAccountDefault("account-1", false)).thenReturn(true);

    assertThat(controller.updateAppAccountUnsetDefault("account-1").getResult()).isTrue();
    verify(appAccountService).updateAppAccountDefault("account-1", false);
  }
}
