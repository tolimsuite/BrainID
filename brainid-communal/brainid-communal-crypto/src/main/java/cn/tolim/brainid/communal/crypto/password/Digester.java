package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

public class Digester {

    private final String algorithm;

    private int iterations;

    Digester(String algorithm, int iterations) {
        if (algorithm == null || algorithm.isBlank()) {
            throw new IllegalArgumentException("Digest algorithm must not be blank");
        }
        this.algorithm = algorithm;
        setIterations(iterations);
    }

    public byte[] digest(byte[] value) {
        return CryptoFacade.digest(algorithm, value, iterations);
    }

    void setIterations(int iterations) {
        if (iterations <= 0) {
            throw new IllegalArgumentException("Iterations value must be greater than zero");
        }
        this.iterations = iterations;
    }
}
