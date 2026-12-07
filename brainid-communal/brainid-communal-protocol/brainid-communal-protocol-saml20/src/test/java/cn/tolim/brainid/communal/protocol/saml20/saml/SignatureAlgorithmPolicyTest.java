package cn.tolim.brainid.communal.protocol.saml20.saml;

import org.junit.jupiter.api.Test;
import org.opensaml.xmlsec.signature.support.SignatureConstants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SignatureAlgorithmPolicyTest {

    @Test
    void acceptsOnlyRsaSha2SignatureAlgorithms() {
        assertThat(SignatureAlgorithmPolicy.signatureAlgorithmUri("RSAwithSHA256"))
                .isEqualTo(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256);
        assertThat(SignatureAlgorithmPolicy.signatureAlgorithmUri("RSAwithSHA384"))
                .isEqualTo(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA384);
        assertThat(SignatureAlgorithmPolicy.signatureAlgorithmUri("RSAwithSHA512"))
                .isEqualTo(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA512);

        assertThatThrownBy(() -> SignatureAlgorithmPolicy.signatureAlgorithmUri("RSAwithMD5"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignatureAlgorithmPolicy.signatureAlgorithmUri("RSAwithSHA1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignatureAlgorithmPolicy.signatureAlgorithmUri("RSAwithRIPEMD160"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignatureAlgorithmPolicy.signatureAlgorithmUri("DSAwithSHA1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignatureAlgorithmPolicy.signatureAlgorithmUri("HMAC-MD5"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsOnlySha2DigestAlgorithms() {
        assertThat(SignatureAlgorithmPolicy.digestAlgorithmUri("SHA256"))
                .isEqualTo(SignatureConstants.ALGO_ID_DIGEST_SHA256);
        assertThat(SignatureAlgorithmPolicy.digestAlgorithmUri("SHA384"))
                .isEqualTo(SignatureConstants.ALGO_ID_DIGEST_SHA384);
        assertThat(SignatureAlgorithmPolicy.digestAlgorithmUri("SHA512"))
                .isEqualTo(SignatureConstants.ALGO_ID_DIGEST_SHA512);

        assertThatThrownBy(() -> SignatureAlgorithmPolicy.digestAlgorithmUri("MD5"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignatureAlgorithmPolicy.digestAlgorithmUri("SHA1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SignatureAlgorithmPolicy.digestAlgorithmUri("RIPEMD-160"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
