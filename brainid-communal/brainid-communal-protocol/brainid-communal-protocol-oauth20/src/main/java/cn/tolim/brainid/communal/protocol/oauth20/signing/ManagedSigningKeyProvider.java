package cn.tolim.brainid.communal.protocol.oauth20.signing;

import cn.tolim.brainid.communal.crypto.jose.PublicJwks;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.keys.SigningKey;
import cn.tolim.brainid.communal.data.keys.SigningKeyPurpose;
import cn.tolim.brainid.communal.data.keys.SigningKeyRepository;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

@Component
public class ManagedSigningKeyProvider {

    // Rotation and retirement take effect within this window because key changes are not pushed.
    private static final long CACHE_TTL_NANOS = Duration.ofSeconds(30).toNanos();

    private final SigningKeyRepository repository;
    private final LongSupplier nanoClock;
    private final ConcurrentHashMap<String, CachedKey> activeKeys = new ConcurrentHashMap<>();

    @Autowired
    public ManagedSigningKeyProvider(SigningKeyRepository repository) {
        this(repository, System::nanoTime);
    }

    ManagedSigningKeyProvider(SigningKeyRepository repository, LongSupplier nanoClock) {
        this.repository = repository;
        this.nanoClock = nanoClock;
    }

    public Optional<ManagedSigningKey> activeForInst(String instId) {
        long now = nanoClock.getAsLong();
        CachedKey cached = activeKeys.get(instId);
        if (cached != null && now - cached.expiresAtNanos() < 0) {
            return cached.key();
        }
        Optional<ManagedSigningKey> key = loadActive(instId);
        activeKeys.put(instId, new CachedKey(key, now + CACHE_TTL_NANOS));
        return key;
    }

    public List<PublicJwks.PublicJwk> publishedForInst(String instId) {
        return repository.findPublished(instId, SigningKeyPurpose.OAUTH).stream()
                .map(key -> PublicJwks.publicJwk(key.publicKey(), key.name(),
                        key.algorithm().name()))
                .toList();
    }

    private Optional<ManagedSigningKey> loadActive(String instId) {
        SigningKey key = repository.findActive(instId, SigningKeyPurpose.OAUTH);
        if (key == null) {
            return Optional.empty();
        }
        return Optional.of(signingKey(key));
    }

    private static ManagedSigningKey signingKey(SigningKey key) {
        String privatePem;
        try {
            privatePem = PasswordReciprocal.getInstance().decoder(key.privateKeyCiphertext());
        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "Managed signing key " + key.name() + " private key could not be decrypted",
                    exception);
        }
        if (privatePem == null || privatePem.isBlank()) {
            throw new IllegalStateException(
                    "Managed signing key " + key.name() + " has no private key material");
        }
        try {
            JWK jwk = JWK.parseFromPEMEncodedObjects(privatePem);
            // The private parameters must reach the signing service; JWKSet.toString() keeps public parts only.
            DefaultJwtSigningAndValidationService signingService =
                    new DefaultJwtSigningAndValidationService(
                            new JWKSet(List.of(jwk)).toString(false),
                            key.name(),
                            key.algorithm().name());
            return new ManagedSigningKey(key.name(), signingService.getDefaultSigningAlgorithm(),
                    signingService);
        } catch (JOSEException | NoSuchAlgorithmException | InvalidKeySpecException
                 | RuntimeException exception) {
            throw new IllegalStateException(
                    "Managed signing key " + key.name() + " cannot sign with algorithm "
                            + key.algorithm().name(), exception);
        }
    }

    private record CachedKey(Optional<ManagedSigningKey> key, long expiresAtNanos) {
    }
}