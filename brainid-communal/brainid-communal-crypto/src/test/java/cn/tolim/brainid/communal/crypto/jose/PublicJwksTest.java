package cn.tolim.brainid.communal.crypto.jose;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PublicJwksTest {

    @Test
    void exposesAnRsaPublicJwkWithThumbprint() {
        CryptoFacade.GeneratedKeyPair pair = CryptoFacade.generateSigningKeyPair("RS256");

        PublicJwks.PublicJwk jwk = PublicJwks.publicJwk(pair.publicKeyPem(), "key-1", "RS256");

        assertThat(jwk.kty()).isEqualTo("RSA");
        assertThat(jwk.use()).isEqualTo("sig");
        assertThat(jwk.kid()).isEqualTo("key-1");
        assertThat(jwk.alg()).isEqualTo("RS256");
        assertThat(jwk.n()).isNotBlank();
        assertThat(jwk.e()).isEqualTo("AQAB");
        assertThat(jwk.crv()).isNull();
        assertThat(jwk.x()).isNull();
        assertThat(jwk.y()).isNull();
        assertThat(jwk.fingerprint())
                .isEqualTo(PublicJwks.fingerprint(pair.publicKeyPem()))
                .isNotBlank();
    }

    @Test
    void exposesAnEcPublicJwkOnTheP256Curve() {
        CryptoFacade.GeneratedKeyPair pair = CryptoFacade.generateSigningKeyPair("ES256");

        PublicJwks.PublicJwk jwk = PublicJwks.publicJwk(pair.publicKeyPem(), "key-2", "ES256");

        assertThat(jwk.kty()).isEqualTo("EC");
        assertThat(jwk.crv()).isEqualTo("P-256");
        assertThat(jwk.x()).isNotBlank();
        assertThat(jwk.y()).isNotBlank();
        assertThat(jwk.n()).isNull();
        assertThat(jwk.e()).isNull();
        assertThat(jwk.fingerprint()).isNotBlank();
    }

    @Test
    void assignsDifferentThumbprintsToDifferentKeys() {
        CryptoFacade.GeneratedKeyPair first = CryptoFacade.generateSigningKeyPair("RS256");
        CryptoFacade.GeneratedKeyPair second = CryptoFacade.generateSigningKeyPair("RS256");

        assertThat(PublicJwks.fingerprint(first.publicKeyPem()))
                .isNotEqualTo(PublicJwks.fingerprint(second.publicKeyPem()));
    }

    @Test
    void rejectsAKeyTypeThatDoesNotMatchTheAlgorithm() {
        CryptoFacade.GeneratedKeyPair pair = CryptoFacade.generateSigningKeyPair("RS256");

        assertThatThrownBy(() -> PublicJwks.publicJwk(pair.publicKeyPem(), "key-3", "ES256"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EC");
    }

    @Test
    void rejectsAPublicKeyThatIsNotPemEncoded() {
        assertThatThrownBy(() -> PublicJwks.publicJwk("not a public key", "key-4", "RS256"))
                .isInstanceOf(IllegalStateException.class);
    }
}