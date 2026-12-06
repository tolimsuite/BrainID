package cn.tolim.brainid.mgpt.application;

import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ApplicationLoginBrandingViews {

    private ApplicationLoginBrandingViews() {
    }

    public record View(
            String appId,
            String instId,
            String displayName,
            String logoUrl,
            String backgroundColor,
            String primaryColor,
            String footerText,
            String customCss,
            String updatedBy,
            Instant updatedDate) {
    }

    public record Update(
            @Size(max = 100) String displayName,
            @Size(max = 500) String logoUrl,
            @Size(max = 32) String backgroundColor,
            @Size(max = 32) String primaryColor,
            @Size(max = 200) String footerText,
            String customCss) {
    }
}