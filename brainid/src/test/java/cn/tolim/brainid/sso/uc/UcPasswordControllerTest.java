package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.impl.PasswordPolicyValidatorServiceImpl;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UcPasswordControllerTest {

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final UcPasswordController controller =
            new UcPasswordController(userInfoService);

    @AfterEach
    void resetRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void surfacesThePasswordPolicyMessage() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT,
                "The new password is too weak");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(userInfoService.changePassword(any(ChangePassword.class))).thenReturn(false);

        assertThatThrownBy(() -> controller.change(
                new UcViews.PasswordChange("old-password", "new-password", "new-password"),
                user()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("too weak");
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        return user;
    }
}
