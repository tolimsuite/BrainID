package cn.tolim.brainid.communal.crypto.jose;

import com.google.common.base.Strings;
import com.nimbusds.jose.JWSAlgorithm;

public class JWSAlgorithmEmbed {

    public static final JWSAlgorithmEmbed NONE = getForAlgorithmName("none");

    private JWSAlgorithm algorithm;

    public JWSAlgorithmEmbed() {

    }

    public JWSAlgorithmEmbed(JWSAlgorithm algorithm) {
        this.algorithm = algorithm;
    }

    public static JWSAlgorithmEmbed getForAlgorithmName(String algorithmName) {
        JWSAlgorithmEmbed ent = new JWSAlgorithmEmbed();
        ent.setAlgorithmName(algorithmName);
        if (ent.getAlgorithm() == null) {
            throw new IllegalArgumentException("JWS algorithm name must not be blank");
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
            algorithm = JWSAlgorithm.parse(algorithmName);
        } else {
            algorithm = null;
        }
    }

    public JWSAlgorithm getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(JWSAlgorithm algorithm) {
        this.algorithm = algorithm;
    }

    @Override
    public String toString() {
        return "JWSAlgorithmEmbed [algorithm=" + algorithm + "]";
    }

}
