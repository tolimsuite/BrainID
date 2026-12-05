package cn.tolim.brainid.communal.data.risk;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CidrMatcherTest {

    @Test
    void matchesIpv4AddressesInsidePrefix() {
        CidrMatcher.Cidr cidr = CidrMatcher.parse("192.168.1.0/24");

        assertThat(cidr.matches("192.168.1.0")).isTrue();
        assertThat(cidr.matches("192.168.1.200")).isTrue();
        assertThat(cidr.matches("192.168.2.1")).isFalse();
        assertThat(cidr.matches("192.168.0.255")).isFalse();
    }

    @Test
    void matchesIpv4PrefixBoundaryBits() {
        CidrMatcher.Cidr cidr = CidrMatcher.parse("192.168.1.0/25");

        assertThat(cidr.matches("192.168.1.127")).isTrue();
        assertThat(cidr.matches("192.168.1.128")).isFalse();
    }

    @Test
    void matchesEveryIpv4AddressForZeroPrefix() {
        CidrMatcher.Cidr cidr = CidrMatcher.parse("0.0.0.0/0");

        assertThat(cidr.matches("203.0.113.9")).isTrue();
        assertThat(cidr.matches("10.1.2.3")).isTrue();
    }

    @Test
    void matchesSingleIpv4HostForFullPrefix() {
        CidrMatcher.Cidr cidr = CidrMatcher.parse("203.0.113.9/32");

        assertThat(cidr.matches("203.0.113.9")).isTrue();
        assertThat(cidr.matches("203.0.113.10")).isFalse();
    }

    @Test
    void treatsBareIpv4LiteralAsSingleHost() {
        CidrMatcher.Cidr cidr = CidrMatcher.parse("198.51.100.7");

        assertThat(cidr.matches("198.51.100.7")).isTrue();
        assertThat(cidr.matches("198.51.100.8")).isFalse();
    }

    @Test
    void matchesIpv6AddressesInsidePrefix() {
        CidrMatcher.Cidr cidr = CidrMatcher.parse("2001:db8::/32");

        assertThat(cidr.matches("2001:db8:1:2::1")).isTrue();
        assertThat(cidr.matches("2001:db8::")).isTrue();
        assertThat(cidr.matches("2001:db9::1")).isFalse();
    }

    @Test
    void matchesSingleIpv6HostForFullPrefix() {
        CidrMatcher.Cidr cidr = CidrMatcher.parse("2001:db8::1/128");

        assertThat(cidr.matches("2001:db8::1")).isTrue();
        assertThat(cidr.matches("2001:db8::2")).isFalse();
    }

    @Test
    void doesNotMatchAcrossAddressFamilies() {
        CidrMatcher.Cidr cidr = CidrMatcher.parse("192.168.1.0/24");

        assertThat(cidr.matches("2001:db8::1")).isFalse();
    }

    @Test
    void normalizesIpv4MappedIpv6Clients() {
        byte[] mapped = CidrMatcher.clientBytes("::ffff:10.1.2.3");

        assertThat(CidrMatcher.parse("10.0.0.0/8").matches(mapped)).isTrue();
        assertThat(CidrMatcher.parse("11.0.0.0/8").matches(mapped)).isFalse();
    }

    @Test
    void rejectsPrefixBeyondAddressWidth() {
        assertThatThrownBy(() -> CidrMatcher.parse("10.0.0.0/33"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exceeds");
        assertThatThrownBy(() -> CidrMatcher.parse("2001:db8::/129"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exceeds");
    }

    @Test
    void rejectsNonLiteralAddresses() {
        assertThatThrownBy(() -> CidrMatcher.parse("example.test/24"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("literal");
        assertThatThrownBy(() -> CidrMatcher.parse("10.0.0.256/24"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("literal");
    }

    @Test
    void rejectsMalformedPrefixAndBlankInput() {
        assertThatThrownBy(() -> CidrMatcher.parse("10.0.0.0/hex"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("prefix");
        assertThatThrownBy(() -> CidrMatcher.parse(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    void reportsValidityWithoutThrowing() {
        assertThat(CidrMatcher.isValid("172.16.0.0/12")).isTrue();
        assertThat(CidrMatcher.isValid("2001:db8::/48")).isTrue();
        assertThat(CidrMatcher.isValid("172.16.0.0/40")).isFalse();
        assertThat(CidrMatcher.isValid("not-an-address")).isFalse();
    }
}