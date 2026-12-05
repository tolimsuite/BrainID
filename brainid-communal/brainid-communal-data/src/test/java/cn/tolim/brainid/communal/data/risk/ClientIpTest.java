package cn.tolim.brainid.communal.data.risk;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpTest {

    @Test
    void usesTheRemoteAddressWhenForwardedHeadersAreNotTrusted() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "203.0.113.9");

        assertThat(ClientIp.resolve(request, false)).isEqualTo("10.0.0.5");
    }

    @Test
    void usesTheRightmostForwardedHopForATrustedProxy() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "203.0.113.9, 198.51.100.7");

        // The left-most value is client supplied; the trusted proxy appends the hop it observed.
        assertThat(ClientIp.resolve(request, true)).isEqualTo("198.51.100.7");
    }

    @Test
    void skipsBlankHops() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "203.0.113.9, ,  ");

        assertThat(ClientIp.resolve(request, true)).isEqualTo("203.0.113.9");
    }

    @Test
    void fallsBackToTheRemoteAddressWithoutForwardedHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");

        assertThat(ClientIp.resolve(request, true)).isEqualTo("10.0.0.5");
    }
}