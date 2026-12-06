package cn.tolim.brainid.uc;

public final class UcCsrfViews {

    private UcCsrfViews() {
    }

    public record Token(String token, String headerName) {
    }
}