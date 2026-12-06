package cn.tolim.brainid.communal.data.identityprovider;

import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;

// The providers decrypt stored API keys through this facade, so management writes must match.
public final class IdentityProviderSecretCipher {

    private IdentityProviderSecretCipher() {
    }

    public static String encrypt(String apiKey) {
        return PasswordReciprocal.getInstance().encode(apiKey);
    }

    public static String decrypt(String ciphertext) {
        return PasswordReciprocal.getInstance().decoder(ciphertext);
    }
}