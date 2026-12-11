package cn.tolim.brainid.protocol.jwt.token;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.CertUtils;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Date;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class JwtUtils {

  private static final Logger logger = LoggerFactory.getLogger(JwtUtils.class);

  public static JWTClaimsSet parserToken(String token, String publicKey) {
    try {
      PublicKey readPublicKey = CertUtils.readPublicKey(publicKey, "");
      if (!(readPublicKey instanceof RSAPublicKey rsaPublicKey)) {
        throw new IllegalArgumentException(Messages.get("error.protocol.jwt.public_key_not_rsa"));
      }
      SignedJWT signedJwt = SignedJWT.parse(token);
      JWSVerifier verifier = new RSASSAVerifier(rsaPublicKey);
      if (!signedJwt.verify(verifier)) {
        throw new IllegalArgumentException(Messages.get("error.protocol.jwt.invalid_signature"));
      }
      JWTClaimsSet claims = signedJwt.getJWTClaimsSet();
      Date expirationTime = claims.getExpirationTime();
      if (expirationTime != null && expirationTime.before(new Date())) {
        throw new IllegalArgumentException(Messages.get("error.protocol.jwt.token_expired"));
      }
      return claims;
    } catch (Exception exception) {
      logger.info(Messages.get("log.protocol.jwt.validation_failed"));
      throw new IllegalArgumentException(
          Messages.get("error.protocol.jwt.invalid_token"), exception);
    }
  }
}
