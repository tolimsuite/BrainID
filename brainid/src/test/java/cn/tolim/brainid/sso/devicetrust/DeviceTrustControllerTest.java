package cn.tolim.brainid.sso.devicetrust;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DeviceTrustControllerTest {

    private final DeviceTrustService service = mock(DeviceTrustService.class);

    private final DeviceTrustController controller = new DeviceTrustController(service,
            new DeviceTrustProperties(false, "BRAINID_TRUSTED_DEVICE", true, "Strict", 3600L));

    @Test
    void registerIssuesAnHttpOnlySecureDeviceCookieAndALocationHeader() {
        UserInfo currentUser = new UserInfo();
        currentUser.setId("user-1");
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        DeviceTrustViews.Device device = new DeviceTrustViews.Device("row-1", "device-01",
                "MacBook", "macOS", "trusted", now, now, null);
        when(service.register(eq(currentUser), any())).thenReturn(device);
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<DeviceTrustViews.Device> result = controller.register(
                new DeviceTrustViews.RegisterRequest("MacBook", "macOS", null),
                currentUser, response);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getHeaders().getLocation()).hasToString(
                ApiVersion.PREFIX + "/uc/devices/row-1");
        assertThat(result.getBody()).isSameAs(device);
        assertThat(response.getHeader("Set-Cookie"))
                .contains("BRAINID_TRUSTED_DEVICE=device-01")
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Strict")
                .contains("Path=/")
                .contains("Max-Age=3600");
    }

    @Test
    void registerLeavesTheCookieInsecureWhenConfiguredForPlainHttp() {
        UserInfo currentUser = new UserInfo();
        currentUser.setId("user-1");
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        DeviceTrustViews.Device device = new DeviceTrustViews.Device("row-1", "device-01",
                null, null, "trusted", now, now, null);
        when(service.register(eq(currentUser), any())).thenReturn(device);
        MockHttpServletResponse response = new MockHttpServletResponse();

        new DeviceTrustController(service,
                new DeviceTrustProperties(false, "BRAINID_TRUSTED_DEVICE", false, "Lax", 3600L))
                .register(new DeviceTrustViews.RegisterRequest(null, null, null),
                        currentUser, response);

        assertThat(response.getHeader("Set-Cookie"))
                .contains("SameSite=Lax")
                .doesNotContain("Secure");
    }
}