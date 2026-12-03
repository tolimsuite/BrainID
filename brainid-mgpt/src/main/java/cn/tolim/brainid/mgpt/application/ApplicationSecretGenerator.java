package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import org.springframework.stereotype.Component;

@Component
public class ApplicationSecretGenerator {

    private static final String ALPHABET =
            "1234567890ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    public String random(int length) {
        StringBuilder secret = new StringBuilder(length);
        for (int index = 0; index < length; index++) {
            secret.append(ALPHABET.charAt(CryptoFacade.randomInt(ALPHABET.length())));
        }
        return secret.toString();
    }
}
