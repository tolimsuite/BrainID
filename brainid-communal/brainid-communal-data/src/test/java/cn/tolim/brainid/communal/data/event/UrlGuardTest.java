package cn.tolim.brainid.communal.data.event;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlGuardTest {

    private static final InetAddress PUBLIC = address("93.184.216.34");

    @Test
    void rejectsLoopbackAddresses() {
        UrlGuard guard = guard(false, "127.0.0.1");

        assertThatThrownBy(() -> guard.validate("http://localhost:9000/hook"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("loopback");
    }

    @Test
    void rejectsPrivateAddresses() {
        assertThatThrownBy(() -> guard(false, "10.1.2.3").validate("https://internal.example/hook"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("loopback, private, link-local or reserved");
        assertThatThrownBy(() -> guard(false, "192.168.1.20").validate("https://internal.example/hook"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void rejectsLinkLocalAndUniqueLocalAddresses() {
        assertThatThrownBy(() -> guard(false, "169.254.169.254")
                .validate("http://metadata.example/latest"))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> guard(false, "fd00::1").validate("https://internal.example/hook"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void rejectsCarrierGradeNatAndBenchmarkAddresses() {
        for (String address : new String[]{"100.64.0.1", "100.127.255.254", "198.18.0.10",
                "198.19.1.1", "0.10.0.1"}) {
            assertThatThrownBy(() -> guard(false, address)
                    .validate("https://reserved.example/hook"))
                    .as(address)
                    .isInstanceOf(ValidationException.class);
        }
    }

    @Test
    void rejectsMulticastAndIpv4MappedAddresses() {
        for (String address : new String[]{"224.0.0.1", "ff02::1", "::ffff:10.0.0.7"}) {
            assertThatThrownBy(() -> guard(false, address)
                    .validate("https://reserved.example/hook"))
                    .as(address)
                    .isInstanceOf(ValidationException.class);
        }
    }

    @Test
    void allowsPublicAddressesAdjacentToTheBlockedRanges() {
        for (String address : new String[]{"100.63.255.255", "100.128.0.1", "198.20.0.1",
                "198.17.255.255"}) {
            UrlGuard guard = guard(false, address);

            assertThatCode(() -> guard.validate("https://hooks.example.com/events"))
                    .as(address)
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void rejectsTheUrlWhenAnyResolvedAddressIsForbidden() {
        UrlGuard guard = new UrlGuard(host -> List.of(PUBLIC, address("127.0.0.1")), false);

        assertThatThrownBy(() -> guard.validate("https://mixed.example/hook"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("mixed.example");
    }

    @Test
    void allowsPublicAddresses() {
        UrlGuard guard = new UrlGuard(host -> List.of(PUBLIC), false);

        assertThatCode(() -> guard.validate("https://hooks.example.com/events")).doesNotThrowAnyException();
    }

    @Test
    void allowsPrivateAddressesWhenConfigured() {
        assertThatCode(() -> guard(true, "10.1.2.3").validate("http://internal.example/hook"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsNonHttpSchemes() {
        assertThatThrownBy(() -> guard(false, "93.184.216.34").validate("ftp://hooks.example/hook"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("http or https");
    }

    @Test
    void rejectsHostsThatCannotBeResolved() {
        UrlGuard guard = new UrlGuard(host -> {
            throw new UnknownHostException(host);
        }, false);

        assertThatThrownBy(() -> guard.validate("https://unknown.example/hook"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be resolved");
    }

    private static UrlGuard guard(boolean allowPrivate, String resolvedAddress) {
        InetAddress address = address(resolvedAddress);
        return new UrlGuard(host -> List.of(address), allowPrivate);
    }

    private static InetAddress address(String literal) {
        try {
            return InetAddress.getByName(literal);
        } catch (UnknownHostException exception) {
            throw new IllegalStateException("Invalid test address: " + literal, exception);
        }
    }
}