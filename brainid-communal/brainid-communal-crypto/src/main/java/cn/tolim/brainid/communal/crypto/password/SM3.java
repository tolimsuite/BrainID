package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

public class SM3 {
    public static byte[] encode(byte[] simple) {
        return CryptoFacade.digest("SM3", simple);
    }

    public static boolean verify(byte[] simple, byte[] cipher) {
        byte[] newHash = encode(simple);
        return CryptoFacade.constantTimeEquals(newHash, cipher);
    }

    public static byte[] hmac(byte[] key, byte[] simple) {
        return CryptoFacade.hmac("HMAC-SM3", key, simple);
    }
}
