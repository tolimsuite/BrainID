package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.sso.interactive.SignViews;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class IdentityProofViews {

    private IdentityProofViews() {
    }

    public record FaceVerifyRequest(
            @NotBlank String username,
            @NotBlank @Size(max = FaceVerificationProvider.MAX_IMAGE_BASE64_LENGTH)
            String imageBase64) {
    }

    public record FaceVerificationView(
            boolean matched,
            double score,
            String subject,
            String message,
            SignViews.Token token) {
    }

    public record IdvCompleteRequest(@NotBlank String reference) {
    }

    public record IdentityVerificationView(
            String id,
            String type,
            String provider,
            String status,
            Double score,
            String reference,
            String detail,
            Instant createdDate) {
    }
}