package cn.tolim.brainid.communal.crypto.signature;

import java.util.Base64;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SignaturesCertificateTest {

    private static final String SUBJECT_PUBLIC_KEY_INFO = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAqQWz6U37IzixgpMctjX7"
            + "6GzRzLWtmLHaAffERVBlsjFhOHmFm/YwpYJ32cPY6IcH7JTzJnwefwPmI+HxaWz+oGIWpJUdjJUEvtz1y"
            + "eCoGMr2+kVDrkoqTEQse4wRj+iFq9O2YzN6DgjnEQ+U91S6lyWivqXgCTIsOD2l17jxQ6NevzPHrzYyh"
            + "jtImupHopJDrVwvhR3vWpDU7nEdXxxMom9Ja35ukF+oDi3PEXKH+/JaUbrjm/Wjl/R46VyLGYd4nOTTZjn"
            + "woD2zq9EbGB1Z7jRAbCBAVeBsWniFT4P79Sa75PsPUA00VrQkoUiuh7gxGJmkQB4gC27arbS++eD6CQID"
            + "AQAB";

    @Test
    void importsAnX509PublicKeyForVerification() {
        try (CryptoFacade crypto = CryptoFacade.create()) {
            String keyId = crypto.signatures().ensureRsaPublicKey(
                    "saml-sp-test", Base64.getDecoder().decode(SUBJECT_PUBLIC_KEY_INFO));

            assertThat(crypto.signatures().publicKeyJwk(keyId).keyId()).isEqualTo("saml-sp-test");
        }
    }
}