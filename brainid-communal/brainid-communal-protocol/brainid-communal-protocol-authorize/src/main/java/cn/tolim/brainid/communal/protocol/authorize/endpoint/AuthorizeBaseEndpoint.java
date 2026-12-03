package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.servlet.ModelAndView;

import java.util.Objects;

public class AuthorizeBaseEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(AuthorizeBaseEndpoint.class);

    @Autowired
    protected ApplicationConfig applicationConfig;

    @Autowired
    protected AppsService appsService;

    @Autowired
    protected AccountsService accountsService;

    protected ApplicationAccessGuard applicationAccessGuard = ApplicationAccessGuard.disabled();

    @Autowired
    protected void setApplicationAccessGuard(ApplicationAccessGuard applicationAccessGuard) {
        this.applicationAccessGuard = applicationAccessGuard;
    }

    protected Apps getApp(String id) {
        return getApp(id, AuthorizationUtils.getUserInfo());
    }

    protected Apps getApp(String id, UserInfo userInfo) {
        Apps app = (Apps) WebContext.getAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP);
        if (StringUtils.isBlank(id)) {
            _logger.error("parameter for app id {}  is null.", id);
        } else {
            // Reload the cached app when the session is missing it or holds a different id.
            if (app == null || !app.getId().equalsIgnoreCase(id)) {
                app = appsService.get(id, true);
            }
            if (app != null) {
                requireSameInstitution(app, userInfo);
                WebContext.setAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP, app);
            }
        }
        if (app == null) {
            _logger.error("Applications id {} is not exist.", id);
        }
        return app;
    }

    static void requireSameInstitution(Apps app, UserInfo userInfo) {
        if (app == null || userInfo == null) {
            return;
        }
        if (!Objects.equals(app.getInstId(), userInfo.getInstId())) {
            throw new AccessDeniedException(
                    "Application does not belong to the current institution.");
        }
    }

    protected Accounts getAccounts(Apps app, UserInfo userInfo) {
        Apps loadApp = getApp(app.getId(), userInfo);

        Accounts account = new Accounts(userInfo.getId(), loadApp.getId());
        account.setUsername(userInfo.getUsername());
        account.setAppName(app.getAppName());

        if (loadApp.getCredential().equalsIgnoreCase(Apps.CREDENTIALS.USER_DEFINED)) {
            account = accountsService.get(Query.builder()
                    .eq("appId", loadApp.getId())
                    .eq("userid", userInfo.getId())
                    .eq("instId", userInfo.getInstId()));
            if (account != null) {
                account.setRelatedPassword(
                        PasswordReciprocal.getInstance().decoder(account.getRelatedPassword()));
            }

        } else if (loadApp.getCredential().equalsIgnoreCase(Apps.CREDENTIALS.SHARED)) {
            account.setRelatedUsername(loadApp.getSharedUsername());
            account.setRelatedPassword(PasswordReciprocal.getInstance().decoder(loadApp.getSharedPassword()));
        } else if (loadApp.getCredential().equalsIgnoreCase(Apps.CREDENTIALS.SYSTEM)) {
            account.setUsername(
                    AbstractAuthorizeAdapter.getValueByUserAttr(userInfo, loadApp.getSystemUserAttr())
            );
            account.setRelatedPassword(
                    PasswordReciprocal.getInstance().decoder(userInfo.getDecipherable()));
        } else if (loadApp.getCredential().equalsIgnoreCase(Apps.CREDENTIALS.NONE)) {
            account.setUsername(userInfo.getUsername());
            account.setRelatedPassword(userInfo.getUsername());

        }
        return account;
    }

    protected boolean canAccessApplication(Apps app) {
        return applicationAccessGuard.isAllowed(app.getId());
    }

    protected void requireApplicationAccess(Apps app) {
        if (!canAccessApplication(app)) {
            throw new AccessDeniedException("Application access denied.");
        }
    }

    protected ModelAndView applicationAccessRefusedView(Apps app) {
        ModelAndView modelAndView = new ModelAndView("authorize/authorize_refused");
        if (app != null) {
            app.transIconBase64();
        }
        modelAndView.addObject("model", app);
        return modelAndView;
    }

    public ModelAndView initCredentialView(String appId, String redirect_uri) {
        String initCredentialURL =
                "" +
                        applicationConfig.getFrontendUri() +
                        "/#/authz/credential?appId=%s&redirect_uri=%s";

        initCredentialURL = String.format(initCredentialURL, appId, redirect_uri);
        _logger.debug("redirect to {}.", initCredentialURL);
        return WebContext.redirect(initCredentialURL);
    }

}
