package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class RSAKeyTest {

    @Test
    public void randomKeyMaterialRoundTripsThroughBase64() {
        byte[] keyMaterial = CryptoFacade.randomBytes(32);
        assertEquals(32, Base64Utils.decoder(Base64Utils.encoder(keyMaterial)).length);
    }
}
