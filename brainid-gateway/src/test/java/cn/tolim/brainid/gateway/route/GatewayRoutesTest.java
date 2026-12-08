package cn.tolim.brainid.gateway.route;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.gateway.config.GatewayProperties;
import org.junit.jupiter.api.Test;

class GatewayRoutesTest {

    private final GatewayRoutes routes = new GatewayRoutes(new GatewayProperties(
            List.of(
                    new GatewayProperties.Route("oauth2", "oauth2", URI.create("http://oauth2:8080"), true),
                    new GatewayProperties.Route(
                            "oauth2-admin", "oauth2/admin", URI.create("http://admin:8080"), true),
                    new GatewayProperties.Route("saml2", "saml2", URI.create("http://saml2:8080"), true)),
            Duration.ofSeconds(1),
            Duration.ofSeconds(2)));

    @Test
    void matchesTheLongestConfiguredPrefix() {
        GatewayRoutes.RouteMatch match = routes.match(ApiVersion.path("oauth2/admin/users")).orElseThrow();

        assertThat(match.route().upstream()).isEqualTo(URI.create("http://admin:8080"));
    }

    @Test
    void matchesThePrefixItself() {
        GatewayRoutes.RouteMatch match = routes.match(ApiVersion.path("oauth2")).orElseThrow();

        assertThat(match.route().id()).isEqualTo("oauth2");
    }

    @Test
    void doesNotMatchAPrefixThatOnlySharesAStringPrefix() {
        assertThat(routes.match(ApiVersion.path("oauth20/token"))).isEmpty();
    }

    @Test
    void returnsAnEmptyMatchWithoutARoute() {
        assertThat(routes.match(ApiVersion.path("unknown"))).isEmpty();
    }
}