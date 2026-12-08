package cn.tolim.brainid.authentication.mfa.totp;

public record TotpEnrollmentView(
        long credentialId,
        String name,
        String secretBase32,
        String otpauthUri,
        String algorithm,
        int digits,
        int periodSeconds) {

    @Override
    public String toString() {
        return "TotpEnrollmentView[credentialId=" + credentialId + ", name=" + name
                + ", algorithm=" + algorithm + ", digits=" + digits + ", periodSeconds=" + periodSeconds + "]";
    }
}