package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.jwt.Hmac512Service;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSObject;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class HMAC512ServiceTest {

    private static String randomSecret() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(64));
    }

    @Test
    void signAndVerifyRoundTrip() throws Exception {
        Hmac512Service service = new Hmac512Service(randomSecret());

        String token = service.sign("{\"sub\":\"alice\"}");

        assertTrue(service.verify(token));
        assertEquals(JWSAlgorithm.HS512, JWSObject.parse(token).getHeader().getAlgorithm());
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        Hmac512Service service = new Hmac512Service(randomSecret());
        String token = service.sign("{\"sub\":\"alice\"}");
        String[] parts = token.split("\\.");
        char replacement = parts[1].charAt(0) == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + replacement + parts[1].substring(1) + "." + parts[2];

        assertFalse(service.verify(tampered));
        assertFalse(service.verify("not-a-token"));
    }
}
