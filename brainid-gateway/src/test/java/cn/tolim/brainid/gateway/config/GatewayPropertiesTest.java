package cn.tolim.brainid.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

class GatewayPropertiesTest {

    @Test
    void requiresAuthenticationByDefault() {
        GatewayProperties properties = new GatewayProperties(
                List.of(new GatewayProperties.Route("sso", "oauth2", URI.create("http://sso:8080"), true)),
                Duration.ofSeconds(1),
                Duration.ofSeconds(2));

        assertThat(properties.routes()).singleElement()
                .satisfies(route -> assertThat(route.authenticationRequired()).isTrue());
    }

    @Test
    void rejectsAnEmptyRouteTable() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties(List.of(), Duration.ofSeconds(1), Duration.ofSeconds(2)))
                .withMessageContaining("routes must not be empty");
    }

    @Test
    void rejectsDuplicateRouteIdsAndPrefixes() {
        GatewayProperties.Route first =
                new GatewayProperties.Route("sso", "oauth2", URI.create("http://sso:8080"), true);
        GatewayProperties.Route duplicateId =
                new GatewayProperties.Route("sso", "saml2", URI.create("http://saml:8080"), true);
        GatewayProperties.Route duplicatePrefix =
                new GatewayProperties.Route("other", "oauth2", URI.create("http://other:8080"), true);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties(
                        List.of(first, duplicateId), Duration.ofSeconds(1), Duration.ofSeconds(2)))
                .withMessageContaining("duplicate gateway route id");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties(
                        List.of(first, duplicatePrefix), Duration.ofSeconds(1), Duration.ofSeconds(2)))
                .withMessageContaining("duplicate gateway route path prefix");
    }

    @Test
    void rejectsPathPrefixesThatEscapeTheVersionedApiSpace() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties.Route(
                        "sso", "/oauth2", URI.create("http://sso:8080"), true))
                .withMessageContaining("path prefix");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties.Route(
                        "sso", "oauth2/../admin", URI.create("http://sso:8080"), true))
                .withMessageContaining("path prefix");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties.Route(
                        "sso", "", URI.create("http://sso:8080"), true))
                .withMessageContaining("path prefix");
    }

    @Test
    void rejectsUpstreamsThatAreNotPlainHttpEndpoints() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties.Route(
                        "sso", "oauth2", URI.create("ftp://sso:8080"), true))
                .withMessageContaining("absolute http(s) URL");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties.Route(
                        "sso", "oauth2", URI.create("http://sso:8080?x=1"), true))
                .withMessageContaining("absolute http(s) URL");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties.Route(
                        "sso", "oauth2", URI.create("http://user:secret@sso:8080"), true))
                .withMessageContaining("absolute http(s) URL");
    }

    @Test
    void rejectsNonPositiveTimeouts() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties(
                        List.of(new GatewayProperties.Route(
                                "sso", "oauth2", URI.create("http://sso:8080"), true)),
                        Duration.ZERO,
                        Duration.ofSeconds(2)))
                .withMessageContaining("connectTimeout");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GatewayProperties(
                        List.of(new GatewayProperties.Route(
                                "sso", "oauth2", URI.create("http://sso:8080"), true)),
                        Duration.ofSeconds(1),
                        Duration.ofSeconds(-1)))
                .withMessageContaining("responseTimeout");
    }
}