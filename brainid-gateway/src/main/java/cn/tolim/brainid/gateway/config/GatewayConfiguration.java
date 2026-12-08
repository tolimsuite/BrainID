package cn.tolim.brainid.gateway.config;

import cn.tolim.brainid.communal.security.adapter.token.JwtTokenVerifier;
import cn.tolim.brainid.gateway.proxy.GatewayProxyFilter;
import cn.tolim.brainid.gateway.proxy.UpstreamClient;
import cn.tolim.brainid.gateway.route.GatewayRoutes;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GatewayProperties.class)
public class GatewayConfiguration {

    @Bean
    public GatewayRoutes gatewayRoutes(GatewayProperties properties) {
        return new GatewayRoutes(properties);
    }

    @Bean(destroyMethod = "close")
    public UpstreamClient upstreamClient(GatewayProperties properties) {
        return new UpstreamClient(properties);
    }

    @Bean
    public GatewayProxyFilter gatewayProxyFilter(
            GatewayRoutes routes, JwtTokenVerifier verifier, UpstreamClient upstream, JsonMapper jsonMapper) {
        return new GatewayProxyFilter(routes, verifier, upstream, jsonMapper);
    }
}