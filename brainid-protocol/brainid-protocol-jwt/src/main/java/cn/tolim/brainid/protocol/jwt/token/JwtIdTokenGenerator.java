package cn.tolim.brainid.protocol.jwt.token;

import cn.tolim.brainid.protocol.jwt.exception.IdTokenGenerateException;
import cn.tolim.brainid.support.util.CertUtils;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.PrivateKey;
import java.time.Instant;
import java.util.Date;

public class JwtIdTokenGenerator implements IdTokenGenerator {

  @Override
  public IdToken generate(IdTokenContext context) {
    try {
      Instant issuedAt = Instant.now();
      Instant expiresAt = issuedAt.plus(context.getIdTokenTimeToLive());
      PrivateKey rsaPrivateKey = CertUtils.readPrivateKey(context.getPrivateKey(), "");
      JWTClaimsSet claims =
          new JWTClaimsSet.Builder()
              .issuer(context.getIssuer())
              .subject(context.getSubject())
              .audience(context.getAudience())
              .issueTime(Date.from(issuedAt))
              .expirationTime(Date.from(expiresAt))
              .build();
      SignedJWT signedJwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
      signedJwt.sign(new RSASSASigner(rsaPrivateKey));
      return IdToken.builder()
          .tokenValue(signedJwt.serialize())
          .issuedAt(issuedAt)
          .expiresAt(expiresAt)
          .build();
    } catch (Exception exception) {
      throw new IdTokenGenerateException(exception);
    }
  }
}
