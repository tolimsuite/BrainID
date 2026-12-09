package cn.tolim.brainid.support.util;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.cert.X509Certificate;
import java.util.Date;
import javax.security.auth.x500.X500Principal;
import org.junit.jupiter.api.Test;

class CertUtilsTest {

  @Test
  void generatesVerifiableSelfSignedCertificate() throws Exception {
    KeyPair keyPair = CryptoFacade.generateRsaKeyPair(2048);
    X500Principal name =
        CertUtils.buildX500Principal("app_test", "BrainID", "Jinan", "Shandong", "CN", "Identity");
    Date notBefore = new Date();
    Date notAfter = new Date(notBefore.getTime() + 24L * 60 * 60 * 1000);

    String pem =
        CertUtils.getCertificate(
            name,
            name,
            BigInteger.ONE,
            notBefore,
            notAfter,
            keyPair.getPublic(),
            keyPair.getPrivate());
    X509Certificate certificate = CertUtils.loadCertFromString(pem);

    certificate.verify(keyPair.getPublic());
    assertThat(CertUtils.readPrivateKey(CertUtils.encodePem(keyPair.getPrivate()), ""))
        .isEqualTo(keyPair.getPrivate());
    assertThat(CertUtils.readPublicKey(CertUtils.encodePem(keyPair.getPublic()), ""))
        .isEqualTo(keyPair.getPublic());
    assertThat(certificate.getSubjectX500Principal()).isEqualTo(name);
    assertThat(certificate.getIssuerX500Principal()).isEqualTo(name);
    assertThat(certificate.getSubjectX500Principal().getName()).contains("CN=app_test");
    assertThat(certificate.getNotAfter()).isAfter(certificate.getNotBefore());
  }
}
