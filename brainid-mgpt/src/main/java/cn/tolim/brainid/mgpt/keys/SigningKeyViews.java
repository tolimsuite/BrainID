package cn.tolim.brainid.mgpt.keys;

import cn.tolim.brainid.communal.crypto.jose.PublicJwks;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class SigningKeyViews {

    private SigningKeyViews() {
    }

    public record GenerateRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank String purpose,
            @NotBlank String algorithm) {
    }

    public record RotateRequest(
            @NotBlank String purpose,
            String algorithm,
            @Size(max = 100) String name) {
    }

    public record SigningKeyView(
            String id,
            String name,
            String purpose,
            String algorithm,
            String publicKey,
            String fingerprint,
            String status,
            String createdBy,
            Instant createdDate,
            Instant activatedDate,
            Instant retiredDate) {
    }

    public record Jwks(List<Jwk> keys) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Jwk(
            String kty,
            String use,
            String kid,
            String alg,
            String crv,
            String n,
            String e,
            String x,
            String y,
            String fingerprint) {

        public static Jwk from(PublicJwks.PublicJwk key) {
            return new Jwk(key.kty(), key.use(), key.kid(), key.alg(), key.crv(), key.n(),
                    key.e(), key.x(), key.y(), key.fingerprint());
        }
    }
}