package cn.tolim.brainid.communal.authentication.core.jwt;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryCongressServiceTest {

    @Test
    void consumeReturnsStoredJwtExactlyOnce() {
        InMemoryCongressService service = new InMemoryCongressService();
        AuthJwt jwt = new AuthJwt(
                "ticket",
                "Bearer",
                "token",
                "refresh",
                300,
                "false",
                "user-1",
                "Alice",
                "alice",
                "Alice",
                "alice@example.com",
                "inst-1",
                "Example",
                0,
                List.of("ROLE_USER"));
        String congress = "congress-" + System.nanoTime();
        service.store(congress, jwt);

        assertThat(service.get(congress)).isSameAs(jwt);
        assertThat(service.consume(congress)).isSameAs(jwt);
        assertThat(service.get(congress)).isNull();
    }
}
