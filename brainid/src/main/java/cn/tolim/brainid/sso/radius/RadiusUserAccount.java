package cn.tolim.brainid.sso.radius;

public final class RadiusUserAccount {

    private final String username;
    private final String encodedPassword;
    private final String decipherable;
    private final int status;
    private final int lockState;

    public RadiusUserAccount(String username, String encodedPassword, String decipherable,
                             int status, int lockState) {
        this.username = username;
        this.encodedPassword = encodedPassword;
        this.decipherable = decipherable;
        this.status = status;
        this.lockState = lockState;
    }

    public String username() {
        return username;
    }

    public String encodedPassword() {
        return encodedPassword;
    }

    public String decipherable() {
        return decipherable;
    }

    public int status() {
        return status;
    }

    public int lockState() {
        return lockState;
    }
}