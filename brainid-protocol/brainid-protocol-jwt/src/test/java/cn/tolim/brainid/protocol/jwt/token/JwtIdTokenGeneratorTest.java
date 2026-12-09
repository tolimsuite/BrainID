package cn.tolim.brainid.protocol.jwt.token;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.util.CertUtils;
import com.nimbusds.jwt.JWTClaimsSet;
import java.security.KeyPair;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class JwtIdTokenGeneratorTest {

  @Test
  void generatesSignedTokenVerifiableWithPublicKey() throws Exception {
    KeyPair keyPair = CryptoFacade.generateRsaKeyPair(2048);
    IdTokenContext context =
        IdTokenContext.builder()
            .issuer("https://idp.example.com")
            .subject("alice")
            .audience("app-code")
            .sessionId("session-id")
            .idTokenTimeToLive(Duration.ofMinutes(5))
            .privateKey(CertUtils.encodePem(keyPair.getPrivate()))
            .build();

    IdToken idToken = new JwtIdTokenGenerator().generate(context);
    JWTClaimsSet claims =
        JwtUtils.parserToken(idToken.getTokenValue(), CertUtils.encodePem(keyPair.getPublic()));

    assertThat(claims.getIssuer()).isEqualTo("https://idp.example.com");
    assertThat(claims.getSubject()).isEqualTo("alice");
    assertThat(claims.getAudience()).containsExactly("app-code");
    assertThat(claims.getIssueTime().toInstant().getEpochSecond())
        .isEqualTo(idToken.getIssuedAt().getEpochSecond());
    assertThat(claims.getExpirationTime().toInstant().getEpochSecond())
        .isEqualTo(idToken.getExpiresAt().getEpochSecond());
  }
}
