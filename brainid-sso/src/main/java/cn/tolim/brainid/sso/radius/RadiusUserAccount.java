package cn.tolim.brainid.sso.radius;

public final class RadiusUserAccount {

    private final String username;
    private final String encodedPassword;
    private final int status;
    private final int lockState;

    public RadiusUserAccount(String username, String encodedPassword, int status,
                             int lockState) {
        this.username = username;
        this.encodedPassword = encodedPassword;
        this.status = status;
        this.lockState = lockState;
    }

    public String username() {
        return username;
    }

    public String encodedPassword() {
        return encodedPassword;
    }

    public int status() {
        return status;
    }

    public int lockState() {
        return lockState;
    }
}