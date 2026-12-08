package cn.tolim.brainid.protocol.cas.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.net.URI;
import java.time.Duration;

import org.junit.jupiter.api.Test;

class CasPropertiesTest {

    private static final Duration TICKET_TTL = Duration.ofMinutes(10);
    private static final Duration SERVICE_TICKET_TTL = Duration.ofMinutes(2);

    @Test
    void acceptsAbsoluteLoginPageAndOptionalDefaultService() {
        CasProperties properties = new CasProperties(
                URI.create("https://login.example.com/signin"),
                URI.create("https://app.example.com/home"),
                TICKET_TTL,
                SERVICE_TICKET_TTL,
                "satoken");

        assertThat(properties.loginPage()).isEqualTo(URI.create("https://login.example.com/signin"));
        assertThat(properties.defaultService()).isEqualTo(URI.create("https://app.example.com/home"));
        assertThat(properties.ticketTtl()).isEqualTo(TICKET_TTL);
        assertThat(properties.serviceTicketTtl()).isEqualTo(SERVICE_TICKET_TTL);
    }

    @Test
    void acceptsRootRelativeLoginPageWithQuery() {
        CasProperties properties = new CasProperties(
                URI.create("/login?tenant=acme"), null, TICKET_TTL, SERVICE_TICKET_TTL, "satoken");

        assertThat(properties.loginPage()).isEqualTo(URI.create("/login?tenant=acme"));
        assertThat(properties.defaultService()).isNull();
    }

    @Test
    void rejectsProtocolRelativeLoginPage() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CasProperties(
                        URI.create("//evil.example.com/login"), null, TICKET_TTL, SERVICE_TICKET_TTL, "satoken"))
                .withMessageContaining("absolute URL or a root-relative path");
    }

    @Test
    void rejectsLoginPageWithFragment() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CasProperties(
                        URI.create("/login#section"), null, TICKET_TTL, SERVICE_TICKET_TTL, "satoken"))
                .withMessageContaining("fragment");
    }

    @Test
    void rejectsRelativeDefaultService() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CasProperties(
                        URI.create("/login"), URI.create("/home"), TICKET_TTL, SERVICE_TICKET_TTL, "satoken"))
                .withMessageContaining("defaultService must be an absolute http(s) URL");
    }

    @Test
    void rejectsServiceTicketTtlAboveTicketTtl() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CasProperties(
                        URI.create("/login"),
                        null,
                        Duration.ofMinutes(1),
                        Duration.ofMinutes(2),
                        "satoken"))
                .withMessageContaining("must not exceed ticketTtl");
    }

    @Test
    void rejectsNonPositiveTtls() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CasProperties(
                        URI.create("/login"), null, Duration.ZERO, Duration.ZERO, "satoken"))
                .withMessageContaining("ticketTtl must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CasProperties(
                        URI.create("/login"), null, TICKET_TTL, Duration.ofSeconds(-1), "satoken"))
                .withMessageContaining("serviceTicketTtl must be positive");
    }

    @Test
    void rejectsBlankTokenName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CasProperties(
                        URI.create("/login"), null, TICKET_TTL, SERVICE_TICKET_TTL, " "))
                .withMessage("tokenName must not be blank");
    }
}