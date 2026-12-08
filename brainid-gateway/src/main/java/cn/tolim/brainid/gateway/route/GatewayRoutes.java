package cn.tolim.brainid.gateway.route;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.gateway.config.GatewayProperties;

public final class GatewayRoutes {

    private final List<RouteMatch> routes;

    public GatewayRoutes(GatewayProperties properties) {
        this.routes = properties.routes().stream()
                .map(route -> new RouteMatch(route, ApiVersion.path(route.pathPrefix())))
                .sorted(Comparator.comparingInt((RouteMatch match) -> match.pathPrefix().length()).reversed())
                .toList();
    }

    public Optional<RouteMatch> match(String path) {
        return routes.stream().filter(route -> route.matches(path)).findFirst();
    }

    public record RouteMatch(GatewayProperties.Route route, String pathPrefix) {

        boolean matches(String path) {
            return path.equals(pathPrefix) || path.startsWith(pathPrefix + "/");
        }
    }
}