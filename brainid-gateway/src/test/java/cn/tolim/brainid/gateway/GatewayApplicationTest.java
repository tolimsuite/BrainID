package cn.tolim.brainid.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

@SpringBootTest(properties = {
        "brainid.gateway.routes[0].id=test",
        "brainid.gateway.routes[0].path-prefix=test",
        "brainid.gateway.routes[0].upstream=http://127.0.0.1:1",
        "brainid.security.adapter.jwt.secret-key=gateway-test-secret"})
class GatewayApplicationTest {

    @Autowired
    private Environment environment;

    @Test
    void contextLoadsWithTheGatewayApplicationNameAndPort() {
        assertThat(environment.getProperty("spring.application.name")).isEqualTo("Gateway");
        assertThat(environment.getProperty("server.port", Integer.class)).isEqualTo(7840);
    }
}