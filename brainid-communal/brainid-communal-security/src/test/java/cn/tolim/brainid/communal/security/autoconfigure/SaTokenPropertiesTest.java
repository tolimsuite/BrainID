package cn.tolim.brainid.communal.security.autoconfigure;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SaTokenPropertiesTest {

    @Test
    void excludesInfrastructureEndpointsByDefault() {
        SaTokenProperties properties = new SaTokenProperties();

        assertThat(properties.getExcludePaths()).contains(
                "/error",
                "/favicon.ico",
                "/swagger-ui/**");
    }

    @Test
    void acceptsConfiguredExcludePaths() {
        SaTokenProperties properties = new SaTokenProperties();
        properties.setExcludePaths(List.of("/public/**"));

        assertThat(properties.getExcludePaths()).containsExactly("/public/**");
    }
}
