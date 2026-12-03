package cn.tolim.brainid.communal.security.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "brainid.security")
public class SaTokenProperties {

    private List<String> excludePaths = new ArrayList<>(List.of(
            "/actuator/" + "**",
            "/error",
            "/favicon.ico",
            "/static/" + "**",
            "/v3/api-docs/" + "**",
            "/swagger-ui/" + "**"));

    public List<String> getExcludePaths() {
        return excludePaths;
    }

    public void setExcludePaths(List<String> excludePaths) {
        this.excludePaths = excludePaths;
    }
}
