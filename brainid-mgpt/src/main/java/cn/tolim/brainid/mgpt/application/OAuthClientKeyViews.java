package cn.tolim.brainid.mgpt.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class OAuthClientKeyViews {

    private OAuthClientKeyViews() {
    }

    public record Key(
            String id,
            String kid,
            String alg,
            String status,
            String createdDate,
            String modifiedDate) {
    }

    public record Create(
            @NotBlank @Size(max = 128)
            @Pattern(regexp = "[A-Za-z0-9._:-]+") String kid,
            @NotBlank @Size(max = 16) String alg,
            @NotBlank @Size(max = 10000) String publicKey) {
    }
}