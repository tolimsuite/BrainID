package cn.tolim.brainid.core.authn.password;

public record PasswordVerification(boolean matched, boolean needsRehash) {

    public PasswordVerification {
        if (!matched && needsRehash) {
            throw new IllegalArgumentException("needsRehash requires a matched password");
        }
    }
}