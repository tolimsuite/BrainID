package cn.tolim.brainid.communal.data.radius;

import java.time.Instant;

public record RadiusClient(
        String id,
        String instId,
        String name,
        String cidr,
        byte[] secretCiphertext,
        int status,
        Instant createdDate) {

    public RadiusClient {
        secretCiphertext = secretCiphertext.clone();
    }

    @Override
    public byte[] secretCiphertext() {
        return secretCiphertext.clone();
    }
}