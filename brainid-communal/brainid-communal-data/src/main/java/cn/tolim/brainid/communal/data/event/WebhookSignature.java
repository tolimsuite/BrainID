package cn.tolim.brainid.communal.data.event;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;

import java.nio.charset.StandardCharsets;

public final class WebhookSignature {

    public static final String PREFIX = "sha256=";

    private WebhookSignature() {
    }

    public static String sign(String secret, String body) {
        byte[] tag = CryptoFacade.hmac("HMAC-SHA256",
                secret.getBytes(StandardCharsets.UTF_8),
                body.getBytes(StandardCharsets.UTF_8));
        return PREFIX + HexUtils.bytes2HexString(tag);
    }
}