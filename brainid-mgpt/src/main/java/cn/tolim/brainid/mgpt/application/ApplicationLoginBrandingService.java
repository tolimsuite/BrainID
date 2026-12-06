package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBranding;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBrandingDraft;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBrandingService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import org.springframework.stereotype.Service;

@Service
public class ApplicationLoginBrandingService {

    private final AppsService appsService;
    private final ConsoleScopeGuard scopeGuard;
    private final AppLoginBrandingService brandingService;

    public ApplicationLoginBrandingService(AppsService appsService,
                                           ConsoleScopeGuard scopeGuard,
                                           AppLoginBrandingService brandingService) {
        this.appsService = appsService;
        this.scopeGuard = scopeGuard;
        this.brandingService = brandingService;
    }

    public ApplicationLoginBrandingViews.View get(String appId, UserInfo currentUser) {
        requireApplication(appId, currentUser);
        return brandingService.find(currentUser.getInstId(), appId)
                .map(this::toView)
                .orElseThrow(() -> new NotFoundException("LOGIN_BRANDING_NOT_FOUND",
                        "Login branding is not configured for application: " + appId));
    }

    public ApplicationLoginBrandingViews.View save(String appId,
                                                   ApplicationLoginBrandingViews.Update request,
                                                   UserInfo currentUser) {
        requireApplication(appId, currentUser);
        AppLoginBranding branding = brandingService.save(
                currentUser.getInstId(),
                appId,
                currentUser.getUsername(),
                new AppLoginBrandingDraft(
                        request.displayName(),
                        request.logoUrl(),
                        request.backgroundColor(),
                        request.primaryColor(),
                        request.footerText(),
                        request.customCss()));
        return toView(branding);
    }

    private void requireApplication(String appId, UserInfo currentUser) {
        Apps application = appsService.get(appId);
        if (application == null
                || !currentUser.getInstId().equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application not found: " + appId);
        }
        scopeGuard.requireApplicationScope(currentUser, application);
    }

    private ApplicationLoginBrandingViews.View toView(AppLoginBranding branding) {
        return new ApplicationLoginBrandingViews.View(
                branding.appId(),
                branding.instId(),
                branding.displayName(),
                branding.logoUrl(),
                branding.backgroundColor(),
                branding.primaryColor(),
                branding.footerText(),
                branding.customCss(),
                branding.updatedBy(),
                branding.updatedDate());
    }
}