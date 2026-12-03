package cn.tolim.brainid.communal.crypto.rsa;

import cn.tolim.spissatus4j.bc.internal.BcSignatureFunction;
import cn.tolim.spissatus4j.bc.provider.BouncyCastleAlgorithmProvider;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmFamily;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmInfo;
import cn.tolim.spissatus4j.contract.algorithm.KeyUsage;
import cn.tolim.spissatus4j.contract.algorithm.SecurityStatus;
import cn.tolim.spissatus4j.contract.crypto.AeadCipher;
import cn.tolim.spissatus4j.contract.crypto.AsymmetricCipher;
import cn.tolim.spissatus4j.contract.crypto.HashFunction;
import cn.tolim.spissatus4j.contract.crypto.KdfFunction;
import cn.tolim.spissatus4j.contract.crypto.MacFunction;
import cn.tolim.spissatus4j.contract.crypto.SignatureFunction;
import cn.tolim.spissatus4j.contract.exception.CryptoException;
import cn.tolim.spissatus4j.contract.runtime.SelfCheckReport;
import cn.tolim.spissatus4j.contract.runtime.SelfCheckResult;
import cn.tolim.spissatus4j.contract.spi.AlgorithmProvider;

import java.security.Provider;
import java.util.List;
import java.util.Set;

public final class RsaPkcs1ShaProvider implements AlgorithmProvider {

    public static final AlgorithmId RSA_PKCS1_SHA256 =
            AlgorithmId.of("RSA-PKCS1-V1.5-SIGNATURE-SHA256");
    public static final AlgorithmId RSA_PKCS1_SHA384 =
            AlgorithmId.of("RSA-PKCS1-V1.5-SIGNATURE-SHA384");
    public static final AlgorithmId RSA_PKCS1_SHA512 =
            AlgorithmId.of("RSA-PKCS1-V1.5-SIGNATURE-SHA512");

    private static final Set<AlgorithmId> SUPPORTED = Set.of(
            RSA_PKCS1_SHA256, RSA_PKCS1_SHA384, RSA_PKCS1_SHA512);
    private static final Provider CRYPTO_PROVIDER = new BouncyCastleAlgorithmProvider()
            .jcaProvider();

    static {
        register(RSA_PKCS1_SHA256);
        register(RSA_PKCS1_SHA384);
        register(RSA_PKCS1_SHA512);
    }

    @Override
    public String providerId() {
        return "brainid-rsa-pkcs1-sha";
    }

    @Override
    public int priority() {
        return 120;
    }

    @Override
    public Set<AlgorithmId> supportedAlgorithms() {
        return SUPPORTED;
    }

    @Override
    public AeadCipher aeadCipher(AlgorithmId algorithm) {
        throw CryptoException.unsupported(algorithm);
    }

    @Override
    public AsymmetricCipher asymmetricCipher(AlgorithmId algorithm) {
        throw CryptoException.unsupported(algorithm);
    }

    @Override
    public HashFunction hash(AlgorithmId algorithm) {
        throw CryptoException.unsupported(algorithm);
    }

    @Override
    public MacFunction mac(AlgorithmId algorithm) {
        throw CryptoException.unsupported(algorithm);
    }

    @Override
    public SignatureFunction signature(AlgorithmId algorithm) {
        String jcaName = switch (algorithm.id()) {
            case "RSA-PKCS1-V1.5-SIGNATURE-SHA256" -> "SHA256withRSA";
            case "RSA-PKCS1-V1.5-SIGNATURE-SHA384" -> "SHA384withRSA";
            case "RSA-PKCS1-V1.5-SIGNATURE-SHA512" -> "SHA512withRSA";
            default -> throw CryptoException.unsupported(algorithm);
        };
        return new BcSignatureFunction(algorithm, jcaName, CRYPTO_PROVIDER);
    }

    @Override
    public KdfFunction kdf(AlgorithmId algorithm) {
        throw CryptoException.unsupported(algorithm);
    }

    @Override
    public SelfCheckReport selfCheck() {
        return SelfCheckReport.of(List.of(SelfCheckResult.up("rsa-pkcs1-sha",
                "RSA PKCS#1 SHA-256/384/512 mappings are available")));
    }

    private static void register(AlgorithmId algorithm) {
        if (!algorithm.isKnown()) {
            cn.tolim.spissatus4j.contract.algorithm.AlgorithmCatalog.registerExternal(
                    new AlgorithmInfo(algorithm, algorithm.id(), AlgorithmFamily.SIGNATURE,
                            SecurityStatus.DEPRECATED, 2048, 0, 0,
                            Set.of(KeyUsage.SIGN, KeyUsage.VERIFY), true, false, false,
                            "RSA PKCS#1 v1.5 JWS compatibility"));
        }
    }
}
