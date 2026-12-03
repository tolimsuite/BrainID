package cn.tolim.brainid.communal.protocol.oauth20.provider.code;

import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryAuthorizationCodeServicesTest {

    @Test
    void consumesAuthorizationCodeOnlyOnce() {
        InMemoryAuthorizationCodeServices services = new InMemoryAuthorizationCodeServices();
        OAuth2Authentication authentication = authentication();
        String code = services.createAuthorizationCode(authentication);

        assertThat(services.consumeAuthorizationCode(code)).isSameAs(authentication);
        assertThatThrownBy(() -> services.consumeAuthorizationCode(code))
                .isInstanceOf(InvalidGrantException.class);
    }

    @Test
    void concurrentConsumersCannotReuseAuthorizationCode() throws Exception {
        InMemoryAuthorizationCodeServices services = new InMemoryAuthorizationCodeServices();
        String code = services.createAuthorizationCode(authentication());
        int callers = 8;
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger rejections = new AtomicInteger();

        try (ExecutorService executor = Executors.newFixedThreadPool(callers)) {
            Future<?>[] futures = new Future<?>[callers];
            for (int index = 0; index < callers; index++) {
                futures[index] = executor.submit(() -> {
                    start.await();
                    try {
                        services.consumeAuthorizationCode(code);
                        successes.incrementAndGet();
                    } catch (InvalidGrantException exception) {
                        rejections.incrementAndGet();
                    }
                    return null;
                });
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
        }

        assertThat(successes.get()).isEqualTo(1);
        assertThat(rejections.get()).isEqualTo(callers - 1);
    }

    private OAuth2Authentication authentication() {
        OAuth2Request request = new OAuth2Request(
                Map.of(), "client-1", Set.of(), true, Set.of("openid"), Set.of(),
                "https://client.example/callback", Set.of("code"), null, null, Map.of());
        return new OAuth2Authentication(request, null);
    }
}
