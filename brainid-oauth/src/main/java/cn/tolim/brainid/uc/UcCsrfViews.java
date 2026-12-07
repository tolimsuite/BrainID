package cn.tolim.brainid.uc;

import io.swagger.v3.oas.annotations.media.Schema;

public final class UcCsrfViews {

    private UcCsrfViews() {
    }

    @Schema(name = "CsrfToken")
    public record Token(String token, String headerName) {
    }
}