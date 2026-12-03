package cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.cipher;

import cn.tolim.brainid.communal.protocol.oauth20.jwt.AlgorithmMetadata;

public interface CipherMetadata extends AlgorithmMetadata {
    int keySize();
}
