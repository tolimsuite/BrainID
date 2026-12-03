package cn.tolim.brainid.communal.crypto.jose;

import com.google.common.base.Strings;
import com.nimbusds.jose.JWEAlgorithm;

public class JWEAlgorithmEmbed {

    public static final JWEAlgorithmEmbed NONE = getForAlgorithmName("none");

    private JWEAlgorithm algorithm;

    public JWEAlgorithmEmbed() {

    }

    public JWEAlgorithmEmbed(JWEAlgorithm algorithm) {
        this.algorithm = algorithm;
    }

    public static JWEAlgorithmEmbed getForAlgorithmName(String algorithmName) {
        JWEAlgorithmEmbed ent = new JWEAlgorithmEmbed();
        ent.setAlgorithmName(algorithmName);
        if (ent.getAlgorithm() == null) {
            throw new IllegalArgumentException("JWE algorithm name must not be blank");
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
            algorithm = JWEAlgorithm.parse(algorithmName);
        } else {
            algorithm = null;
        }
    }

    @Override
    public String toString() {
        return "JWEAlgorithmEmbed [algorithm=" + algorithm + "]";
    }

    public JWEAlgorithm getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(JWEAlgorithm algorithm) {
        this.algorithm = algorithm;
    }

}
