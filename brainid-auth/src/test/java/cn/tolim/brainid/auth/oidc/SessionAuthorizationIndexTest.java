package cn.tolim.brainid.auth.oidc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SetOperations;

class SessionAuthorizationIndexTest {

  private static final String KEY = "brainid:oidc:internal:sid:sid-1";

  private final RedisOperations<String, String> redisOperations = mock(RedisOperations.class);
  private final SetOperations<String, String> setOperations = mock(SetOperations.class);
  private final SessionAuthorizationIndex index = new SessionAuthorizationIndex(redisOperations);

  @BeforeEach
  void setUp() {
    when(redisOperations.opsForSet()).thenReturn(setOperations);
  }

  @Test
  void addStoresTheAuthorizationIdWithExpiry() {
    index.add("sid-1", "authorization-1");

    verify(setOperations).add(KEY, "authorization-1");
    verify(redisOperations).expire(KEY, Duration.ofHours(8));
  }

  @Test
  void authorizationIdsReturnsEmptySetWhenNothingIsIndexed() {
    when(setOperations.members(anyString())).thenReturn(null);

    assertThat(index.authorizationIds("sid-1")).isEmpty();
  }

  @Test
  void authorizationIdsReturnsIndexedIds() {
    when(setOperations.members(KEY)).thenReturn(Set.of("authorization-1"));

    assertThat(index.authorizationIds("sid-1")).containsExactly("authorization-1");
  }

  @Test
  void clearDeletesTheSessionIndex() {
    index.clear("sid-1");

    verify(redisOperations).delete(KEY);
  }
}
