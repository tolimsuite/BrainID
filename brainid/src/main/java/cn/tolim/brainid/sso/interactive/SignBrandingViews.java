package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.data.appbranding.AppLoginBranding;

public final class SignBrandingViews {

    private SignBrandingViews() {
    }

    public record Branding(
            String displayName,
            String logoUrl,
            String backgroundColor,
            String primaryColor,
            String footerText,
            String customCss) {

        public static Branding from(AppLoginBranding branding) {
            return new Branding(
                    branding.displayName(),
                    branding.logoUrl(),
                    branding.backgroundColor(),
                    branding.primaryColor(),
                    branding.footerText(),
                    branding.customCss());
        }
    }
}