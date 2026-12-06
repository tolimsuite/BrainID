package cn.tolim.brainid.communal.protocol.oauth20.signing;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.jose.PublicJwks;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.keys.SigningKey;
import cn.tolim.brainid.communal.data.keys.SigningKeyAlgorithm;
import cn.tolim.brainid.communal.data.keys.SigningKeyPurpose;
import cn.tolim.brainid.communal.data.keys.SigningKeyRepository;
import cn.tolim.brainid.communal.data.keys.SigningKeyStatus;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ManagedSigningKeyProviderTest {

    private static final String RECIPROCAL_KEY = "0123456789abcdef0123456789abcdef";

    private final SigningKeyRepository repository = mock(SigningKeyRepository.class);

    @BeforeAll
    static void configureReciprocalKey() {
        PasswordReciprocal.setReciprocalKey(RECIPROCAL_KEY);
    }

    @Test
    void activeForInstDecryptsThePrivateKeyAndSignsWithTheStoredAlgorithm() throws Exception {
        CryptoFacade.GeneratedKeyPair pair = CryptoFacade.generateSigningKeyPair("RS256");
        when(repository.findActive("inst-1", SigningKeyPurpose.OAUTH))
                .thenReturn(signingKey("oauth-1", SigningKeyAlgorithm.RS256, pair));
        ManagedSigningKeyProvider provider = new ManagedSigningKeyProvider(repository);

        ManagedSigningKey managedKey = provider.activeForInst("inst-1").orElseThrow();

        assertThat(managedKey.keyId()).isEqualTo("oauth-1");
        assertThat(managedKey.algorithm()).isEqualTo(JWSAlgorithm.RS256);
        SignedJWT idToken = new SignedJWT(
                new JWSHeader.Builder(managedKey.algorithm()).keyID(managedKey.keyId()).build(),
                new JWTClaimsSet.Builder().subject("subject-1").build());
        managedKey.signingService().signJwt(idToken);

        assertThat(publicVerifier(pair.publicKeyPem(), "oauth-1").validateSignature(idToken)).isTrue();
        assertThat(idToken.getHeader().getKeyID()).isEqualTo("oauth-1");
    }

    @Test
    void activeForInstReturnsEmptyWhenNoActiveKeyExists() {
        when(repository.findActive("inst-1", SigningKeyPurpose.OAUTH)).thenReturn(null);
        ManagedSigningKeyProvider provider = new ManagedSigningKeyProvider(repository);

        assertThat(provider.activeForInst("inst-1")).isEmpty();
    }

    @Test
    void activeForInstCachesForThirtySecondsAndPicksUpRotationAfterwards() {
        CryptoFacade.GeneratedKeyPair pair = CryptoFacade.generateSigningKeyPair("RS256");
        when(repository.findActive("inst-1", SigningKeyPurpose.OAUTH))
                .thenReturn(signingKey("oauth-1", SigningKeyAlgorithm.RS256, pair),
                        signingKey("oauth-2", SigningKeyAlgorithm.RS256, pair));
        AtomicLong nanoClock = new AtomicLong();
        ManagedSigningKeyProvider provider = new ManagedSigningKeyProvider(repository, nanoClock::get);

        assertThat(provider.activeForInst("inst-1").orElseThrow().keyId()).isEqualTo("oauth-1");
        assertThat(provider.activeForInst("inst-1").orElseThrow().keyId()).isEqualTo("oauth-1");
        verify(repository, times(1)).findActive("inst-1", SigningKeyPurpose.OAUTH);

        nanoClock.addAndGet(Duration.ofSeconds(30).toNanos() + 1);

        assertThat(provider.activeForInst("inst-1").orElseThrow().keyId()).isEqualTo("oauth-2");
        verify(repository, times(2)).findActive("inst-1", SigningKeyPurpose.OAUTH);
    }

    @Test
    void activeForInstFailsWhenTheStoredAlgorithmCannotSign() {
        CryptoFacade.GeneratedKeyPair pair = CryptoFacade.generateSigningKeyPair("RS384");
        when(repository.findActive("inst-1", SigningKeyPurpose.OAUTH))
                .thenReturn(signingKey("oauth-384", SigningKeyAlgorithm.RS384, pair));
        ManagedSigningKeyProvider provider = new ManagedSigningKeyProvider(repository);

        assertThatThrownBy(() -> provider.activeForInst("inst-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("oauth-384")
                .hasMessageContaining("RS384");
    }

    @Test
    void activeForInstFailsWhenTheStoredPrivateKeyCannotBeDecrypted() {
        CryptoFacade.GeneratedKeyPair pair = CryptoFacade.generateSigningKeyPair("RS256");
        SigningKey key = new SigningKey("id-oauth-1", "inst-1", "oauth-1",
                SigningKeyPurpose.OAUTH, SigningKeyAlgorithm.RS256, pair.publicKeyPem(),
                "not-a-ciphertext", SigningKeyStatus.ACTIVE, "tester", Instant.now(),
                Instant.now(), null);
        when(repository.findActive("inst-1", SigningKeyPurpose.OAUTH)).thenReturn(key);
        ManagedSigningKeyProvider provider = new ManagedSigningKeyProvider(repository);

        assertThatThrownBy(() -> provider.activeForInst("inst-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("could not be decrypted");
    }

    @Test
    void publishedForInstMapsActiveAndRetiredKeysToPublicJwks() {
        CryptoFacade.GeneratedKeyPair pair = CryptoFacade.generateSigningKeyPair("RS256");
        when(repository.findPublished("inst-1", SigningKeyPurpose.OAUTH)).thenReturn(List.of(
                signingKey("oauth-1", SigningKeyAlgorithm.RS256, pair),
                signingKey("oauth-2", SigningKeyAlgorithm.RS256, pair)));
        ManagedSigningKeyProvider provider = new ManagedSigningKeyProvider(repository);

        List<PublicJwks.PublicJwk> jwks = provider.publishedForInst("inst-1");

        assertThat(jwks).extracting(PublicJwks.PublicJwk::kid)
                .containsExactly("oauth-1", "oauth-2");
        assertThat(jwks).allSatisfy(jwk -> {
            assertThat(jwk.kty()).isEqualTo("RSA");
            assertThat(jwk.use()).isEqualTo("sig");
            assertThat(jwk.alg()).isEqualTo("RS256");
            assertThat(jwk.n()).isNotBlank();
            assertThat(jwk.e()).isNotBlank();
            assertThat(jwk.fingerprint()).isNotBlank();
        });
    }

    private static SigningKey signingKey(String name, SigningKeyAlgorithm algorithm,
                                         CryptoFacade.GeneratedKeyPair pair) {
        Instant now = Instant.now();
        return new SigningKey("id-" + name, "inst-1", name, SigningKeyPurpose.OAUTH, algorithm,
                pair.publicKeyPem(), PasswordReciprocal.getInstance().encode(pair.privateKeyPem()),
                SigningKeyStatus.ACTIVE, "tester", now, now, null);
    }

    private static DefaultJwtSigningAndValidationService publicVerifier(String publicKeyPem,
                                                                       String keyId) throws Exception {
        JWK jwk = JWK.parseFromPEMEncodedObjects(publicKeyPem);
        return new DefaultJwtSigningAndValidationService(
                new JWKSet(List.of(jwk)).toString(), keyId, "RS256");
    }
}