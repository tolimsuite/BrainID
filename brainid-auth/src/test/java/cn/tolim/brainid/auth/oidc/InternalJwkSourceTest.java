package cn.tolim.brainid.auth.oidc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import com.nimbusds.jose.jwk.RSAKey;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.ValueOperations;

class InternalJwkSourceTest {

  private static final String JWK_KEY = "brainid:oidc:internal:jwk";

  private final RedisOperations<String, String> redisOperations = mock(RedisOperations.class);
  private final ValueOperations<String, String> valueOperations = mock(ValueOperations.class);

  @Test
  void generatesAndPersistsAKeyOnFirstUse() throws Exception {
    when(redisOperations.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(JWK_KEY)).thenReturn(null);
    InternalJwkSource jwkSource = new InternalJwkSource(redisOperations);

    RSAKey key = jwkSource.signingKey();

    assertThat(key.getKeyID()).isNotBlank();
    ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
    verify(valueOperations).set(eq(JWK_KEY), stored.capture());
    assertThat(stored.getValue()).contains("\"kty\":\"RSA\"").contains("\"d\"");
    assertThat(jwkSource.signingKey()).isSameAs(key);
    verify(valueOperations, times(1)).get(anyString());
  }

  @Test
  void loadsThePersistedKey() throws Exception {
    KeyPair keyPair = CryptoFacade.generateRsaKeyPair(2048);
    RSAKey persisted =
        new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
            .privateKey((RSAPrivateKey) keyPair.getPrivate())
            .keyID("persisted-key")
            .build();
    when(redisOperations.opsForValue()).thenReturn(valueOperations);
    when(valueOperations.get(JWK_KEY)).thenReturn(persisted.toJSONString());
    InternalJwkSource jwkSource = new InternalJwkSource(redisOperations);

    assertThat(jwkSource.signingKey().getKeyID()).isEqualTo("persisted-key");
    verify(valueOperations, never()).set(anyString(), anyString());
  }
}
