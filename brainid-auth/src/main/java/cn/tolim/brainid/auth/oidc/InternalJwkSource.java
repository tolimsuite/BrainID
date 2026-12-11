package cn.tolim.brainid.auth.oidc;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.i18n.Messages;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.util.StringUtils;

public class InternalJwkSource implements JWKSource<SecurityContext> {

  private static final String JWK_KEY = "brainid:oidc:internal:jwk";

  private final RedisOperations<String, String> redisOperations;

  private volatile RSAKey signingKey;

  public InternalJwkSource(RedisOperations<String, String> redisOperations) {
    this.redisOperations = redisOperations;
  }

  @Override
  public List<JWK> get(JWKSelector jwkSelector, SecurityContext context) {
    return jwkSelector.select(new JWKSet(signingKey()));
  }

  public RSAKey signingKey() {
    RSAKey key = this.signingKey;
    if (key == null) {
      synchronized (this) {
        key = this.signingKey;
        if (key == null) {
          key = loadOrCreate();
          this.signingKey = key;
        }
      }
    }
    return key;
  }

  private RSAKey loadOrCreate() {
    String stored = redisOperations.opsForValue().get(JWK_KEY);
    if (StringUtils.hasText(stored)) {
      try {
        return (RSAKey) JWK.parse(stored);
      } catch (ParseException e) {
        throw new IllegalStateException(Messages.get("error.auth.oidc.jwk_parse_failed"), e);
      }
    }
    try {
      KeyPair keyPair = CryptoFacade.generateRsaKeyPair(2048);
      RSAKey jwk =
          new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
              .privateKey((RSAPrivateKey) keyPair.getPrivate())
              .keyID(UUID.randomUUID().toString())
              .build();
      redisOperations.opsForValue().set(JWK_KEY, jwk.toJSONString());
      return jwk;
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(Messages.get("error.auth.oidc.jwk_generate_failed"), e);
    }
  }
}
