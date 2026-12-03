package cn.tolim.brainid.communal.datasource.cache.impl;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryMomentaryServiceTest {

    @Test
    void storesValuesPerSessionAndRemovesThem() {
        InMemoryMomentaryService service = new InMemoryMomentaryService();
        String sessionId = "session-" + System.nanoTime();

        service.put(sessionId, "captcha", "1234");

        assertThat(service.get(sessionId, "captcha")).isEqualTo("1234");
        assertThat(service.get("another-session", "captcha")).isNull();
        assertThat(service.remove(sessionId, "captcha")).isEqualTo("1234");
        assertThat(service.get(sessionId, "captcha")).isNull();
    }
}
