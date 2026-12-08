package cn.tolim.brainid.communal.context.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ClientAddressesTest {

    @Test
    void takesFirstValidAddressFromChain() {
        assertThat(ClientAddresses.fromXForwardedFor("203.0.113.7, 10.0.0.1")).contains("203.0.113.7");
    }

    @Test
    void skipsInvalidEntries() {
        assertThat(ClientAddresses.fromXForwardedFor("unknown, 203.0.113.7")).contains("203.0.113.7");
    }

    @Test
    void supportsIpv6Addresses() {
        assertThat(ClientAddresses.fromXForwardedFor("2400:3200::1")).contains("2400:3200::1");
    }

    @Test
    void returnsEmptyWhenNoLiteralExists() {
        assertThat(ClientAddresses.fromXForwardedFor("proxy.example.com")).isEmpty();
    }

    @Test
    void returnsEmptyForBlankOrAbsentHeader() {
        assertThat(ClientAddresses.fromXForwardedFor(null)).isEmpty();
        assertThat(ClientAddresses.fromXForwardedFor(" ")).isEmpty();
    }

    @Test
    void stripsPortFromIpv4Entry() {
        assertThat(ClientAddresses.fromXForwardedFor("203.0.113.7:8080")).contains("203.0.113.7");
        assertThat(ClientAddresses.fromXForwardedFor("203.0.113.7:8080, 10.0.0.1")).contains("203.0.113.7");
    }

    @Test
    void unwrapsBracketedIpv6Entry() {
        assertThat(ClientAddresses.fromXForwardedFor("[2400:3200::1]:443")).contains("2400:3200::1");
        assertThat(ClientAddresses.fromXForwardedFor("[2400:3200::1]")).contains("2400:3200::1");
    }

    @Test
    void skipsEntriesWithInvalidHostOrPort() {
        assertThat(ClientAddresses.fromXForwardedFor("203.0.113.7:99999")).isEmpty();
        assertThat(ClientAddresses.fromXForwardedFor("203.0.113.7:http")).isEmpty();
        assertThat(ClientAddresses.fromXForwardedFor("proxy.example.com:8080")).isEmpty();
        assertThat(ClientAddresses.fromXForwardedFor("[proxy.example.com]:8080")).isEmpty();
    }

    @Test
    void keepsBareIpv6LiteralWithTrailingHextet() {
        assertThat(ClientAddresses.fromXForwardedFor("2001:db8::1:8080")).contains("2001:db8::1:8080");
    }

    @Test
    void picksFirstValidEntryAcrossFormats() {
        assertThat(ClientAddresses.fromXForwardedFor("unknown, [2400:3200::1]:443, 203.0.113.7"))
                .contains("2400:3200::1");
    }
}