package cn.tolim.brainid.sso.accounts;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.http.Cookie;

import static org.assertj.core.api.Assertions.assertThat;

class DeviceIdentifierTest {

    private final DeviceIdentifier deviceIdentifier = new DeviceIdentifier();

    @Test
    void createsAnHttpOnlyNonSecureCookieWhenTheRequestHasNoDeviceCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        String deviceId = deviceIdentifier.resolve(request, response);

        assertThat(deviceId).matches("[A-Za-z0-9_-]{32}");
        assertThat(response.getHeader("Set-Cookie"))
                .contains("BRAINID_DEVICE=" + deviceId)
                .containsIgnoringCase("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/")
                .doesNotContain("Secure");
    }

    @Test
    void marksTheCookieSecureWhenTheRequestUsesHttps() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        deviceIdentifier.resolve(request, response);

        assertThat(response.getHeader("Set-Cookie")).contains("Secure");
    }

    @Test
    void reusesAValidDeviceCookieWithoutIssuingANewOne() {
        String existing = "abcdefghijklmnopqrstuvwxyz012345";
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(DeviceIdentifier.COOKIE_NAME, existing));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(deviceIdentifier.resolve(request, response)).isEqualTo(existing);
        assertThat(response.getHeader("Set-Cookie")).isNull();
    }

    @Test
    void replacesAMalformedDeviceCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie(DeviceIdentifier.COOKIE_NAME, "short"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        String deviceId = deviceIdentifier.resolve(request, response);

        assertThat(deviceId).matches("[A-Za-z0-9_-]{32}").isNotEqualTo("short");
        assertThat(response.getHeader("Set-Cookie")).contains("BRAINID_DEVICE=" + deviceId);
    }

    @Test
    void readingWithoutCookiesReturnsNull() {
        assertThat(deviceIdentifier.readExisting(new MockHttpServletRequest())).isNull();
    }
}