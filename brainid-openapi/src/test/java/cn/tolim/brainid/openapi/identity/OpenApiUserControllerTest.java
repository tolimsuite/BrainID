package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpenApiUserControllerTest {

    private final OpenApiUserService userService = mock(OpenApiUserService.class);
    private final OpenApiUserController controller = new OpenApiUserController(userService);

    @Test
    void readsUsersFromTheAuthenticatedTenant() {
        when(userService.get("inst-1", "user-1")).thenReturn(view());

        UserView result = controller.get("user-1", request("inst-1"));

        assertThat(result.id()).isEqualTo("user-1");
        assertThat(result.username()).isEqualTo("alice");
    }

    @Test
    void listsUsersWithPageMetadataFromTheRequest() {
        OpenApiPage<UserView> page = OpenApiPage.of(List.of(view()), 2, 10, 11);
        when(userService.list("inst-1", "alice", null, null, 2, 10)).thenReturn(page);

        OpenApiPage<UserView> result = controller.list(2, 10, "alice", null, null,
                request("inst-1"));

        assertThat(result.items()).hasSize(1);
        assertThat(result.totalPages()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(11);
    }

    @Test
    void deletesWithNoContent() {
        ResponseEntity<Void> response = controller.delete("user-1", request("inst-1"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(userService).delete("inst-1", "user-1");
    }

    @Test
    void createsWithCreatedStatus() {
        when(userService.create(eq("inst-1"), any(UserCreateRequest.class)))
                .thenReturn(view());
        MockHttpServletRequest request = request("inst-1");
        request.setMethod("POST");
        request.setRequestURI("/apis/brainid.tolim.cn/v1alpha1/open/idm/Users");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            ResponseEntity<UserView> response = controller.create(
                    new UserCreateRequest("alice", null, null, null, null, null, null),
                    request);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(response.getHeaders().getLocation()).isNotNull();
            assertThat(response.getBody().id()).isEqualTo("user-1");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    private static MockHttpServletRequest request(String instId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(OpenApiTenant.INST_ID_ATTRIBUTE, instId);
        return request;
    }

    private static UserView view() {
        return new UserView("user-1", "alice", "Alice", "alice@example.com", null,
                "org-1", true, 1, null);
    }
}