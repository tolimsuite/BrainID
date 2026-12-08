package cn.tolim.brainid.communal.crypto.facade;

import java.util.List;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.communal.crypto.cipher.DataCipher;
import cn.tolim.brainid.communal.crypto.comparison.ConstantTime;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.password.PasswordHasher;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;
import cn.tolim.brainid.communal.crypto.signature.HmacSignatures;
import cn.tolim.brainid.communal.crypto.signature.Signatures;
import cn.tolim.brainid.communal.crypto.totp.Totp;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.algorithm.KeyUsage;
import cn.tolim.spissatus4j.contract.api.Spissatus;
import cn.tolim.spissatus4j.contract.api.SpissatusBuilder;
import cn.tolim.spissatus4j.contract.key.KeyDescriptor;
import cn.tolim.spissatus4j.contract.key.KeyGenerationRequest;
import cn.tolim.spissatus4j.contract.key.KeyId;
import cn.tolim.spissatus4j.contract.key.KeyManager;
import cn.tolim.spissatus4j.contract.key.KeyType;
import cn.tolim.spissatus4j.contract.policy.CallerContext;
import cn.tolim.spissatus4j.core.builder.SpissatusBuilders;
import cn.tolim.spissatus4j.core.runtime.DefaultConstantTimeComparator;

public final class CryptoFacade implements AutoCloseable {

    private final Spissatus spissatus;
    private final CallerContext caller;
    private final KeyManager keyManager;
    private final Digests digests;
    private final RandomTokens randomTokens;
    private final ConstantTime constantTime;
    private final DataCipher dataCipher;
    private final PasswordHasher passwordHasher;
    private final HmacSignatures hmacSignatures;
    private final Signatures signatures;
    private final Totp totp;

    private CryptoFacade(Spissatus spissatus) {
        CallerContext caller = CallerContext.system();
        this.spissatus = spissatus;
        this.caller = caller;
        this.keyManager = spissatus.keyManager();
        this.digests = new Digests(spissatus.crypto(), caller);
        this.randomTokens = new RandomTokens(spissatus.crypto());
        this.constantTime = new ConstantTime(new DefaultConstantTimeComparator());
        this.dataCipher = new DataCipher(spissatus, caller);
        this.passwordHasher = new PasswordHasher(spissatus.crypto(), constantTime, caller);
        this.hmacSignatures = new HmacSignatures(spissatus.crypto(), spissatus.keyManager(), caller);
        this.signatures = new Signatures(spissatus.crypto(), spissatus.keyManager(), caller);
        this.totp = new Totp(hmacSignatures, spissatus.keyManager(), randomTokens, constantTime, caller);
    }

    public static CryptoFacade create() {
        return create(Map.of());
    }

    public static CryptoFacade create(Map<String, String> settings) {
        SpissatusBuilder builder = SpissatusBuilders.builder()
                .discoverModules(true)
                .failClosed(true);
        settings.forEach(builder::setting);
        Spissatus spissatus = builder.build();
        return new CryptoFacade(spissatus);
    }

    public Digests digests() {
        return digests;
    }

    public RandomTokens randomTokens() {
        return randomTokens;
    }

    public ConstantTime constantTime() {
        return constantTime;
    }

    public DataCipher dataCipher() {
        return dataCipher;
    }

    public String seal(String keyId, String plaintext) {
        ensureDataKey(keyId);
        return dataCipher.seal(keyId, plaintext);
    }

    public String open(String sealedText) {
        return dataCipher.open(sealedText);
    }

    private void ensureDataKey(String keyId) {
        try {
            KeyId id = KeyId.of(keyId);
            List<KeyDescriptor> versions = keyManager.versions(id, caller);
            if (versions.isEmpty()) {
                keyManager.generate(KeyGenerationRequest.builder(
                                KeyType.AES, AlgorithmId.AES_GCM,
                                Set.of(KeyUsage.ENCRYPT, KeyUsage.DECRYPT))
                        .keyId(id)
                        .keyBits(256)
                        .build(), caller);
            }
        } catch (cn.tolim.brainid.communal.crypto.error.CryptoException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new cn.tolim.brainid.communal.crypto.error.CryptoException(
                    "cannot ensure data key " + keyId, e);
        }
    }

    public PasswordHasher passwordHasher() {
        return passwordHasher;
    }

    public HmacSignatures hmacSignatures() {
        return hmacSignatures;
    }

    public Signatures signatures() {
        return signatures;
    }

    public Totp totp() {
        return totp;
    }

    @Override
    public void close() {
        spissatus.close();
    }
}