package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBrandingService;
import org.springframework.stereotype.Service;

@Service
public class SignBrandingService {

    private final AppLoginBrandingService brandingService;

    public SignBrandingService(AppLoginBrandingService brandingService) {
        this.brandingService = brandingService;
    }

    public SignBrandingViews.Branding loginBranding(String appId) {
        return brandingService.findForLogin(appId)
                .map(SignBrandingViews.Branding::from)
                .orElseThrow(() -> new NotFoundException("LOGIN_BRANDING_NOT_FOUND",
                        "Login branding is not configured for application: " + appId));
    }
}