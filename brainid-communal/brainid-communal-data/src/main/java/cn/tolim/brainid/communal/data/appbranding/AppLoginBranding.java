package cn.tolim.brainid.communal.data.appbranding;

import java.time.Instant;

public record AppLoginBranding(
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