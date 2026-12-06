package cn.tolim.brainid.sso.passwordless;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class PasswordlessViews {

    private PasswordlessViews() {
    }

    public record AccountRequest(
            @NotBlank @Size(max = 320) String account) {
    }

    public record EmailOtpVerification(
            @NotBlank @Size(max = 320) String account,
            @NotBlank @Pattern(regexp = "\\d{6}") String code) {
    }
}