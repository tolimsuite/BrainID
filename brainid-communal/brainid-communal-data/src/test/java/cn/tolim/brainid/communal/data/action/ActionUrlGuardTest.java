package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ActionUrlGuardTest {

    @Test
    void rejectsLoopbackEndpoints() {
        for (String endpoint : new String[]{
                "http://127.0.0.1/hook",
                "https://127.5.5.5/hook",
                "http://[::1]/hook",
                "http://localhost/hook"}) {
            assertRejected(endpoint);
        }
    }

    @Test
    void rejectsPrivateEndpoints() {
        for (String endpoint : new String[]{
                "http://10.1.2.3/hook",
                "http://172.16.5.4/hook",
                "http://192.168.1.10/hook",
                "http://[fd00::1]/hook"}) {
            assertRejected(endpoint);
        }
    }

    @Test
    void rejectsLinkLocalEndpoints() {
        for (String endpoint : new String[]{
                "http://169.254.169.254/latest/meta-data",
                "http://[fe80::1]/hook"}) {
            assertRejected(endpoint);
        }
    }

    @Test
    void rejectsReservedAndMulticastEndpoints() {
        for (String endpoint : new String[]{
                "http://100.64.0.1/hook",
                "http://100.127.255.254/hook",
                "http://198.18.0.10/hook",
                "http://198.19.255.1/hook",
                "http://224.0.0.1/hook",
                "http://[ff02::1]/hook"}) {
            assertRejected(endpoint);
        }
    }

    @Test
    void allowsAddressesAdjacentToTheReservedRanges() {
        for (String endpoint : new String[]{
                "http://100.63.255.255/hook",
                "http://100.128.0.1/hook",
                "http://198.17.255.255/hook",
                "http://198.20.0.1/hook"}) {
            assertThatCode(() -> ActionUrlGuard.requireAllowed(endpoint, false))
                    .as(endpoint)
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void rejectsUnsupportedSchemesAndHosts() {
        for (String endpoint : new String[]{
                "file:///etc/passwd",
                "ftp://hooks.example.com/hook",
                "http:///hook",
                "",
                "not a url"}) {
            assertRejected(endpoint);
        }
    }

    @Test
    void allowsPublicEndpoints() {
        assertThatCode(() -> ActionUrlGuard.requireAllowed("https://93.184.216.34/hook", false))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsInternalEndpointsWhenPrivateHostsArePermitted() {
        assertThatCode(() -> ActionUrlGuard.requireAllowed("http://10.1.2.3/hook", true))
                .doesNotThrowAnyException();
    }

    private static void assertRejected(String endpoint) {
        assertThatThrownBy(() -> ActionUrlGuard.requireAllowed(endpoint, false))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACTION_HOOK_FAILED"));
    }
}