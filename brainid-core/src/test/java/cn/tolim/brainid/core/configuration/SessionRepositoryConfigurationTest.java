package cn.tolim.brainid.core.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import java.util.Map;
import java.util.function.BiFunction;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.session.MapSession;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;

class SessionRepositoryConfigurationTest {

  @Test
  void discardsSessionEntriesWithoutMetadata() {
    BiFunction<String, Map<String, Object>, MapSession> mapper = captureMapper();

    MapSession session = mapper.apply("session-id", Map.of("sessionAttr:key", "value"));

    assertThat(session).isNull();
  }

  @Test
  void mapsSessionEntriesWithMetadata() {
    BiFunction<String, Map<String, Object>, MapSession> mapper = captureMapper();
    Map<String, Object> entries =
        Map.of(
            "creationTime", 1L,
            "lastAccessedTime", 2L,
            "maxInactiveInterval", 60,
            "sessionAttr:key", "value");

    MapSession session = mapper.apply("session-id", entries);

    assertThat(session).isNotNull();
    assertThat(session.getId()).isEqualTo("session-id");
    Object attribute = session.getAttribute("key");
    assertThat(attribute).isEqualTo("value");
  }

  private BiFunction<String, Map<String, Object>, MapSession> captureMapper() {
    SessionRepositoryCustomizer<RedisIndexedSessionRepository> customizer =
        new SessionRepositoryConfiguration().discardUnreadableRedisSessions();
    RedisIndexedSessionRepository repository = mock(RedisIndexedSessionRepository.class);
    AtomicReference<BiFunction<String, Map<String, Object>, MapSession>> mapper =
        new AtomicReference<>();
    doAnswer(
            invocation -> {
              mapper.set(invocation.getArgument(0));
              return null;
            })
        .when(repository)
        .setRedisSessionMapper(any());

    customizer.customize(repository);

    assertThat(mapper.get()).isNotNull();
    return mapper.get();
  }
}
