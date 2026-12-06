package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UcAppPasswordServiceTest {

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AppsService appsService = mock(AppsService.class);
    private final UcAppPasswordService service =
            new UcAppPasswordService(userInfoService, passwordEncoder, appsService);

    @BeforeAll
    static void configureReciprocalKey() {
        PasswordReciprocal.setReciprocalKey("01234567890123456789012345678901");
    }

    @Test
    void setRejectsConfirmationMismatch() {
        UserInfo user = user("u-1", "i-1");

        assertThatThrownBy(() -> service.set(user,
                new UcAppPasswordViews.SetRequest("old", "new-pass", "other-pass")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("do not match");
        verify(userInfoService, never()).updateAppLoginPassword(any());
    }

    @Test
    void setRejectsIncorrectAccountPassword() {
        UserInfo user = user("u-1", "i-1");
        UserInfo stored = user("u-1", "i-1");
        stored.setPassword("encoded-account-password");
        when(userInfoService.get("u-1")).thenReturn(stored);
        when(passwordEncoder.matches("wrong", "encoded-account-password")).thenReturn(false);

        assertThatThrownBy(() -> service.set(user,
                new UcAppPasswordViews.SetRequest("wrong", "new-pass", "new-pass")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("account password");
    }

    @Test
    void setStoresAnEncodedApplicationPassword() {
        UserInfo user = user("u-1", "i-1");
        UserInfo stored = user("u-1", "i-1");
        stored.setPassword("encoded-account-password");
        when(userInfoService.get("u-1")).thenReturn(stored);
        when(passwordEncoder.matches("account-pass", "encoded-account-password")).thenReturn(true);
        when(userInfoService.updateAppLoginPassword(stored)).thenReturn(true);

        UcAppPasswordViews.AppPasswordStatus status = service.set(user,
                new UcAppPasswordViews.SetRequest("account-pass", "new-pass", "new-pass"));

        assertThat(status.configured()).isTrue();
        assertThat(stored.getAppLoginPassword()).isNotBlank().isNotEqualTo("new-pass");
        assertThat(user.getAppLoginPassword()).isEqualTo(stored.getAppLoginPassword());
        verify(userInfoService).updateAppLoginPassword(stored);
    }

    @Test
    void updateProtectedAppsDeduplicatesAndValidatesInstitution() {
        UserInfo user = user("u-1", "i-1");
        UserInfo stored = user("u-1", "i-1");
        when(userInfoService.get("u-1")).thenReturn(stored);
        when(appsService.get("app-1", true)).thenReturn(app("app-1", "i-1"));
        when(userInfoService.updateProtectedApps(stored)).thenReturn(true);

        UcAppPasswordViews.AppPasswordStatus status = service.updateProtectedApps(user,
                new UcAppPasswordViews.ProtectedAppsRequest(List.of("app-1", "app-1")));

        assertThat(status.protectedApps()).containsExactly("app-1");
        assertThat(stored.getProtectedApps()).isEqualTo("app-1");
        verify(userInfoService).updateProtectedApps(stored);
    }

    @Test
    void updateProtectedAppsRejectsForeignApplications() {
        UserInfo user = user("u-1", "i-1");
        UserInfo stored = user("u-1", "i-1");
        when(userInfoService.get("u-1")).thenReturn(stored);
        when(appsService.get("app-2", true)).thenReturn(app("app-2", "i-2"));

        assertThatThrownBy(() -> service.updateProtectedApps(user,
                new UcAppPasswordViews.ProtectedAppsRequest(List.of("app-2"))))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not available");
    }

    private static UserInfo user(String id, String instId) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setInstId(instId);
        user.setUsername("user-" + id);
        return user;
    }

    private static Apps app(String id, String instId) {
        Apps app = new Apps();
        app.setId(id);
        app.setInstId(instId);
        return app;
    }
}