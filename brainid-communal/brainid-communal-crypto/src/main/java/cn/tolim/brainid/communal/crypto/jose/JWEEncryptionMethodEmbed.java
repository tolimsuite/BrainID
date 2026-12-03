package cn.tolim.brainid.communal.crypto.jose;

import com.google.common.base.Strings;
import com.nimbusds.jose.EncryptionMethod;

public class JWEEncryptionMethodEmbed {

    public static final JWEEncryptionMethodEmbed NONE = getForAlgorithmName("none");

    private EncryptionMethod algorithm;

    public JWEEncryptionMethodEmbed() {

    }

    public JWEEncryptionMethodEmbed(EncryptionMethod algorithm) {
        this.algorithm = algorithm;
    }

    public static JWEEncryptionMethodEmbed getForAlgorithmName(String algorithmName) {
        JWEEncryptionMethodEmbed ent = new JWEEncryptionMethodEmbed();
        ent.setAlgorithmName(algorithmName);
        if (ent.getAlgorithm() == null) {
            throw new IllegalArgumentException("JWE encryption method name must not be blank");
        }
        return ent;
    }

    public String getAlgorithmName() {
        if (algorithm != null) {
            return algorithm.getName();
        } else {
            return null;
        }
    }

    public void setAlgorithmName(String algorithmName) {
        if (!Strings.isNullOrEmpty(algorithmName)) {
            algorithm = EncryptionMethod.parse(algorithmName);
        } else {
            algorithm = null;
        }
    }

    @Override
    public String toString() {
        return "JWEEncryptionMethodEmbed [algorithm=" + algorithm + "]";
    }

    public EncryptionMethod getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(EncryptionMethod algorithm) {
        this.algorithm = algorithm;
    }

}
