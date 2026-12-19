package cn.tolim.brainid.openapi.authorization.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;

class RedisAccessTokenStoreTest {

  @Test
  @SuppressWarnings("unchecked")
  void reportsRemainingLifetimeOfTheTokenKey() {
    RedisTemplate<Object, Object> redisTemplate = mock(RedisTemplate.class);
    when(redisTemplate.getExpire("brainid:openapi:access_token:token-value", TimeUnit.SECONDS))
        .thenReturn(42L);
    RedisAccessTokenStore store = new RedisAccessTokenStore(redisTemplate);

    assertThat(store.findRemainingExpiresIn("token-value")).isEqualTo(42L);
  }
}
