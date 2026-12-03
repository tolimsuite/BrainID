package cn.tolim.brainid.communal.protocol.cas.ticket;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProxyTicketImplTest {

    @Test
    void acceptsOnlyTargetServiceBoundAtIssueTime() {
        ProxyTicketImpl ticket = new ProxyTicketImpl(
                null, null, "https://target.example/service");

        assertThat(ticket.isValidFor(
                new SimpleWebApplicationServiceImpl("https://target.example/service"))).isTrue();
        assertThat(ticket.isValidFor(
                new SimpleWebApplicationServiceImpl("https://other.example/service"))).isFalse();
    }

    @Test
    void rejectsTicketWithoutStoredTargetService() {
        ProxyTicketImpl ticket = new ProxyTicketImpl(null, null);

        assertThat(ticket.isValidFor(
                new SimpleWebApplicationServiceImpl("https://target.example/service"))).isFalse();
    }
}
