package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OpenApiUserControllerTest {

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final OpenApiUserController controller =
            new OpenApiUserController(userInfoService);

    @Test
    void returnsUsersFromTheAuthenticatedTenant() {
        UserInfo user = user("user-1", "inst-1");
        when(userInfoService.get("user-1")).thenReturn(user);

        OpenApiUserController.UserView view =
                controller.get("user-1", request("inst-1"));

        assertThat(view.id()).isEqualTo("user-1");
        assertThat(view.username()).isEqualTo("alice");
    }

    @Test
    void rejectsUsersFromAnotherTenant() {
        when(userInfoService.get("user-1")).thenReturn(user("user-1", "inst-2"));

        assertThatThrownBy(() -> controller.get("user-1", request("inst-1")))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("user-1");
    }

    private static MockHttpServletRequest request(String instId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(OpenApiPrincipal.ATTRIBUTE,
                new OpenApiPrincipal("order", instId));
        return request;
    }

    private static UserInfo user(String id, String instId) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername("alice");
        user.setInstId(instId);
        user.setStatus(1);
        return user;
    }
}
