package cn.tolim.brainid.communal.core.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class IpAddressesTest {

    @Test
    void parsesIpv4AsFourBytes() {
        assertThat(IpAddresses.parse("114.114.114.114")).hasSize(4);
    }

    @Test
    void parsesIpv6AsSixteenBytes() {
        assertThat(IpAddresses.parse("2400:3200::1")).hasSize(16);
    }

    @Test
    void rejectsBlankAddress() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> IpAddresses.parse(" "))
                .withMessage("ip must not be blank");
    }

    @Test
    void rejectsMalformedAddress() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> IpAddresses.parse("not-an-ip"))
                .withMessageStartingWith("invalid ip: ");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> IpAddresses.parse("999.999.999.999"))
                .withMessageStartingWith("invalid ip: ");
    }

    @Test
    void rejectsAddressWithPort() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> IpAddresses.parse("203.0.113.7:8080"))
                .withMessageStartingWith("invalid ip: ");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> IpAddresses.parse("[2400:3200::1]:443"))
                .withMessageStartingWith("invalid ip: ");
    }

    @Test
    void rejectsMissingAddress() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> IpAddresses.parse(null))
                .withMessage("ip must not be blank");
    }

    @Test
    void ignoresSurroundingWhitespace() {
        assertThat(IpAddresses.parse(" 114.114.114.114 ")).hasSize(4);
    }

    @Test
    void parsesIpv4MappedIpv6AsIpv4() {
        assertThat(IpAddresses.parse("::ffff:114.114.114.114")).hasSize(4);
    }
}