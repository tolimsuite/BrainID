package cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign;

import cn.tolim.brainid.communal.protocol.oauth20.jwt.AlgorithmMetadata;

public interface Signer extends AlgorithmMetadata {
    byte[] sign(byte[] bytes);
}
