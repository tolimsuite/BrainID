package cn.tolim.brainid.sso.radius;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RadiusClientFilterTest {

    @Test
    void allowsClientsInsideTheConfiguredSubnets() {
        RadiusClientFilter filter = new RadiusClientFilter(List.of("10.0.0.0/24", "192.168.1.0/24"));

        assertThat(filter.allows("10.0.0.7")).isTrue();
        assertThat(filter.allows("192.168.1.200")).isTrue();
        assertThat(filter.allows("10.0.1.7")).isFalse();
        assertThat(filter.allows("192.168.2.1")).isFalse();
    }

    @Test
    void handlesIpv6ClientsAndZoneSuffixes() {
        RadiusClientFilter filter = new RadiusClientFilter(List.of("fd00::/8"));

        assertThat(filter.allows("fd12:3456::1")).isTrue();
        assertThat(filter.allows("fe80::1%en0")).isFalse();
        assertThat(filter.allows("2001:db8::1")).isFalse();
    }

    @Test
    void rejectsBlankClientAddresses() {
        RadiusClientFilter filter = new RadiusClientFilter(List.of("10.0.0.0/8"));

        assertThat(filter.allows(null)).isFalse();
        assertThat(filter.allows(" ")).isFalse();
        assertThat(filter.allows("not-an-address")).isFalse();
    }

    @Test
    void requiresAtLeastOneSubnet() {
        assertThatThrownBy(() -> new RadiusClientFilter(List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("allowed-clients");
    }
}