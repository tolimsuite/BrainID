package cn.tolim.brainid.protocol.cas.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class CasTicketIdTest {

    @Test
    void parsesServiceTicket() {
        CasTicketId ticket = CasTicketId.parse("ST-abc_DEF-123").orElseThrow();

        assertThat(ticket.value()).isEqualTo("ST-abc_DEF-123");
    }

    @Test
    void parsesTicketWithSurroundingWhitespace() {
        assertThat(CasTicketId.parse(" ST-abc ").orElseThrow().value()).isEqualTo("ST-abc");
    }

    @Test
    void rejectsMissingValues() {
        assertThat(CasTicketId.parse(null)).isEmpty();
        assertThat(CasTicketId.parse("")).isEmpty();
        assertThat(CasTicketId.parse("  ")).isEmpty();
    }

    @Test
    void rejectsTicketsWithoutServicePrefix() {
        assertThat(CasTicketId.parse("TGT-abc")).isEmpty();
        assertThat(CasTicketId.parse("abc")).isEmpty();
    }

    @Test
    void rejectsTicketsWithUnsafeCharacters() {
        assertThat(CasTicketId.parse("ST-abc def")).isEmpty();
        assertThat(CasTicketId.parse("ST-abc/def")).isEmpty();
        assertThat(CasTicketId.parse("ST-abc%00")).isEmpty();
    }

    @Test
    void rejectsOversizedTickets() {
        String oversized = "ST-" + "a".repeat(254);

        assertThat(CasTicketId.parse(oversized)).isEmpty();
    }

    @Test
    void constructorRejectsMalformedValue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CasTicketId("bogus"))
                .withMessageContaining("service ticket does not match");
    }
}