package cn.tolim.brainid.protocol.cas.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CasServiceUrlTest {

    @Test
    void parsesAbsoluteHttpUrlWithQuery() {
        CasServiceUrl service = CasServiceUrl.parse("https://app.example.com/callback?tenant=acme").orElseThrow();

        assertThat(service.uri().getHost()).isEqualTo("app.example.com");
        assertThat(service.uri().getRawQuery()).isEqualTo("tenant=acme");
    }

    @Test
    void parsesUrlWithSurroundingWhitespace() {
        CasServiceUrl service = CasServiceUrl.parse("  https://app.example.com/callback  ").orElseThrow();

        assertThat(service.uri().toString()).isEqualTo("https://app.example.com/callback");
    }

    @Test
    void rejectsMissingValues() {
        assertThat(CasServiceUrl.parse(null)).isEmpty();
        assertThat(CasServiceUrl.parse("")).isEmpty();
        assertThat(CasServiceUrl.parse("   ")).isEmpty();
    }

    @Test
    void rejectsRelativeAndNonHttpUrls() {
        assertThat(CasServiceUrl.parse("/callback")).isEmpty();
        assertThat(CasServiceUrl.parse("app.example.com/callback")).isEmpty();
        assertThat(CasServiceUrl.parse("ftp://app.example.com/callback")).isEmpty();
        assertThat(CasServiceUrl.parse("javascript:alert(1)")).isEmpty();
    }

    @Test
    void rejectsUrlWithFragment() {
        assertThat(CasServiceUrl.parse("https://app.example.com/callback#section")).isEmpty();
    }

    @Test
    void rejectsOversizedUrl() {
        String oversized = "https://app.example.com/" + "a".repeat(CasServiceUrl.MAX_LENGTH);

        assertThat(CasServiceUrl.parse(oversized)).isEmpty();
    }

    @Test
    void appendsTicketWithQuestionMarkWhenNoQueryExists() {
        CasServiceUrl service = CasServiceUrl.parse("https://app.example.com/callback").orElseThrow();

        assertThat(service.withTicket("ST-abc")).isEqualTo("https://app.example.com/callback?ticket=ST-abc");
    }

    @Test
    void appendsTicketWithAmpersandWhenQueryExists() {
        CasServiceUrl service = CasServiceUrl.parse("https://app.example.com/callback?tenant=acme").orElseThrow();

        assertThat(service.withTicket("ST-abc"))
                .isEqualTo("https://app.example.com/callback?tenant=acme&ticket=ST-abc");
    }

    @Test
    void appendsTicketWithoutSeparatorWhenUrlEndsWithQuestionMark() {
        CasServiceUrl service = CasServiceUrl.parse("https://app.example.com/callback?").orElseThrow();

        assertThat(service.withTicket("ST-abc")).isEqualTo("https://app.example.com/callback?ticket=ST-abc");
    }
}