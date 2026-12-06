package cn.tolim.brainid.sso.uc;

public final class UcCsrfViews {

    private UcCsrfViews() {
    }

    public record Token(String token, String headerName) {
    }
}