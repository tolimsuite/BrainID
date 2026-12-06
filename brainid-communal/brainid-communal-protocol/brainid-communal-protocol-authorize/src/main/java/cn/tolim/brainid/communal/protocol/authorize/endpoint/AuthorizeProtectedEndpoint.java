package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ProtectedAppGuard;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.net.URI;

@ConditionalOnProtocolEndpoints
@Controller
public class AuthorizeProtectedEndpoint {

    @GetMapping(ApiVersion.PREFIX + "/authz/protected/forward")
    public ModelAndView forwardProtectedForward(
            @RequestParam(required = false) String appId,
            HttpServletRequest request) {
        Object requestedRedirect = request.getAttribute("redirect_uri");
        if (requestedRedirect == null) {
            requestedRedirect = request.getParameter("redirect_uri");
        }
        String redirectUri = requestedRedirect == null ? null : requestedRedirect.toString();
        String error = StringUtils.isBlank(redirectUri) ? "The redirect target is missing." : null;
        return forwardView(appId, redirectUri, error);
    }

    @RequestMapping(value = ApiVersion.PREFIX + "/authz/protected",
            method = {RequestMethod.GET, RequestMethod.POST})
    public ModelAndView authorizeProtected(
            @RequestParam String password,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam(required = false) String appId,
            @CurrentUser UserInfo currentUser) {
        String redirectProblem = validateRedirect(appId, redirectUri);
        if (redirectProblem != null) {
            return forwardView(appId, redirectUri, redirectProblem);
        }
        if (!PasswordReciprocal.getInstance().matches(password, currentUser.getAppLoginPassword())) {
            return forwardView(appId, redirectUri, "The application password is not correct.");
        }
        if (StringUtils.isNotBlank(appId)) {
            ProtectedAppGuard.markValidated(appId);
        }
        WebContext.setAttribute(WebConstants.CURRENT_SINGLESIGNON_URI, redirectUri);
        return WebContext.redirect(redirectUri);
    }

    private static String validateRedirect(String appId, String redirectUri) {
        if (StringUtils.isBlank(redirectUri)) {
            return "The redirect target is missing.";
        }
        if (StringUtils.isNotBlank(appId)) {
            return redirectUri.startsWith(ApiVersion.PREFIX + "/authz/")
                    ? null : "The redirect target is not allowed.";
        }
        if (redirectUri.startsWith("//")) {
            return "The redirect target is not allowed.";
        }
        try {
            URI uri = URI.create(redirectUri);
            String scheme = uri.getScheme();
            if (scheme == null) {
                return redirectUri.startsWith("/") ? null : "The redirect target is not allowed.";
            }
            return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)
                    ? null : "The redirect target is not allowed.";
        } catch (IllegalArgumentException exception) {
            return "The redirect target is not allowed.";
        }
    }

    private static ModelAndView forwardView(String appId, String redirectUri, String error) {
        ModelAndView modelAndView = new ModelAndView("authorize/protected/forward");
        if (redirectUri != null) {
            modelAndView.addObject("redirect_uri", redirectUri);
        }
        if (appId != null) {
            modelAndView.addObject("appId", appId);
        }
        modelAndView.addObject("action", ApiVersion.PREFIX + "/authz/protected");
        if (error != null) {
            modelAndView.addObject("error", error);
        }
        return modelAndView;
    }
}