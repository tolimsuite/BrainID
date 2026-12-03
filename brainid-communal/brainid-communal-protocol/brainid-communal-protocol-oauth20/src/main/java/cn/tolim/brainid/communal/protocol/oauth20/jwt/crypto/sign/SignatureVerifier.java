package cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign;

import cn.tolim.brainid.communal.protocol.oauth20.jwt.AlgorithmMetadata;

public interface SignatureVerifier extends AlgorithmMetadata {
    void verify(byte[] content, byte[] signature);
}
