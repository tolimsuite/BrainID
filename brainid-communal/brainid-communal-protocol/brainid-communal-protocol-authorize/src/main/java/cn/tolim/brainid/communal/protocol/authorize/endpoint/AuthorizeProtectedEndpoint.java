package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

@ConditionalOnProtocolEndpoints
@Controller
public class AuthorizeProtectedEndpoint {

    @GetMapping(ApiVersion.PREFIX + "/authz/protected/forward")
    public ModelAndView forwardProtectedForward(
            HttpServletRequest request) {
        Object requestedRedirect = request.getAttribute("redirect_uri");
        if (requestedRedirect == null) {
            requestedRedirect = request.getParameter("redirect_uri");
        }
        if (requestedRedirect == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Protected application redirect URI is missing.");
        }
        String redirectUri = requestedRedirect.toString();
        ModelAndView modelAndView = new ModelAndView("authorize/protected/forward");
        modelAndView.addObject("redirect_uri", redirectUri);
        modelAndView.addObject("action", ApiVersion.PREFIX + "/authz/protected");
        return modelAndView;
    }

    @RequestMapping(value = ApiVersion.PREFIX + "/authz/protected",
            method = {RequestMethod.GET, RequestMethod.POST})
    public ModelAndView authorizeProtected(
            @RequestParam String password,
            @RequestParam("redirect_uri") String redirectUri,
            @CurrentUser UserInfo currentUser) {
        if (currentUser.getAppLoginPassword().equals(PasswordReciprocal.getInstance().encode(password))) {
            WebContext.setAttribute(WebConstants.CURRENT_SINGLESIGNON_URI, redirectUri);
            return WebContext.redirect(redirectUri);
        }

        ModelAndView modelAndView = new ModelAndView("authorize/protected/forward");
        modelAndView.addObject("redirect_uri", redirectUri);
        modelAndView.addObject("action", ApiVersion.PREFIX + "/authz/protected");
        return modelAndView;
    }

}
