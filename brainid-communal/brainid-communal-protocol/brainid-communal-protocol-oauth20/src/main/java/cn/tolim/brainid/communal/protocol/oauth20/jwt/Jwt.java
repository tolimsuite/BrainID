package cn.tolim.brainid.communal.protocol.oauth20.jwt;

import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.SignatureVerifier;

public interface Jwt extends BinaryFormat {
    String getClaims();

    String getEncoded();

    void verifySignature(SignatureVerifier verifier);
}
