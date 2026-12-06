package cn.tolim.brainid.sso.devicetrust;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DeviceTrustFilterTest {

    private final DeviceTrustService deviceTrustService = mock(DeviceTrustService.class);

    @Test
    void disabledEnforcementLetsSignInThroughWithoutADeviceCookie() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(false).doFilter(signInRequest(), response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(200);
        verifyNoInteractions(deviceTrustService);
    }

    @Test
    void enforcedSignInWithoutADeviceCookieIsRejected() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(true).doFilter(signInRequest(), response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("DEVICE_TRUST_REQUIRED");
        assertThat(chain.getRequest()).isNull();
        verifyNoInteractions(deviceTrustService);
    }

    @Test
    void enforcedSignInWithAnUntrustedDeviceIsRejected() throws Exception {
        when(deviceTrustService.isTrustedDevice("unknown-device-01")).thenReturn(false);
        MockHttpServletRequest request = signInRequest();
        request.setCookies(new Cookie("BRAINID_TRUSTED_DEVICE", "unknown-device-01"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(true).doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("DEVICE_TRUST_UNTRUSTED");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void enforcedSignInWithATrustedDevicePasses() throws Exception {
        when(deviceTrustService.isTrustedDevice("trusted-device-001")).thenReturn(true);
        MockHttpServletRequest request = signInRequest();
        request.setCookies(new Cookie("CUSTOM_DEVICE_COOKIE", "trusted-device-001"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        new DeviceTrustFilter(deviceTrustService, new DeviceTrustProperties(
                true, "CUSTOM_DEVICE_COOKIE", true, "Lax", 3600L))
                .doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void enforcedSignInWithABlankDeviceCookieIsRejected() throws Exception {
        MockHttpServletRequest request = signInRequest();
        request.setCookies(new Cookie("BRAINID_TRUSTED_DEVICE", " "));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(true).doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("DEVICE_TRUST_REQUIRED");
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void requestsOtherThanSignInAreNotEnforced() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", ApiVersion.PREFIX + "/sign/login/session");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(true).doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        verifyNoInteractions(deviceTrustService);
    }

    private DeviceTrustFilter filter(boolean enforce) {
        return new DeviceTrustFilter(deviceTrustService, new DeviceTrustProperties(
                enforce, "BRAINID_TRUSTED_DEVICE", true, "Lax", 31536000L));
    }

    private static MockHttpServletRequest signInRequest() {
        return new MockHttpServletRequest(
                "POST", ApiVersion.PREFIX + "/sign/login/signin");
    }
}