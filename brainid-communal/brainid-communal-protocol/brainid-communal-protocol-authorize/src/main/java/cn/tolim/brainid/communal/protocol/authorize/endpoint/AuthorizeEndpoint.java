package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.protocol.ConstsProtocols;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsCasDetailsService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

@Tag(name = "1-2认证总地址文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class AuthorizeEndpoint extends AuthorizeBaseEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(AuthorizeEndpoint.class);

    @Autowired
    AppsCasDetailsService casDetailsService;

    @Operation(summary = "认证总地址接口", description = "参数应用ID，分发到不同应用的认证地址", method = "GET")
    @GetMapping(ApiVersion.PREFIX + "/authz/{id}")
    public ModelAndView authorize(HttpServletRequest request, @PathVariable String id) {
        Apps app = getApp(id);
        if (!canAccessApplication(app)) {
            return applicationAccessRefusedView(app);
        }
        WebContext.setAttribute(WebConstants.SINGLE_SIGN_ON_APP_ID, app.getId());
        ModelAndView modelAndView = WebContext.redirect(app.getLoginUrl());

        if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.EXTENDED_API)) {
            modelAndView = WebContext.forward(ApiVersion.PREFIX + "/authz/api/" + app.getId());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.FORMBASED)) {
            modelAndView = WebContext.forward(ApiVersion.PREFIX + "/authz/formbased/" + app.getId());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.OAUTH20)) {
            modelAndView = WebContext.forward(ApiVersion.PREFIX + "/authz/oauth/v20/" + app.getId());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.OAUTH21)) {
            modelAndView = WebContext.redirect(app.getLoginUrl());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.OPEN_ID_CONNECT10)) {
            modelAndView = WebContext.forward(ApiVersion.PREFIX + "/authz/oauth/v20/" + app.getId());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.SAML20)) {
            modelAndView = WebContext.forward(ApiVersion.PREFIX + "/authz/saml20/idpinit/" + app.getId());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.TOKENBASED)) {
            modelAndView = WebContext.forward(ApiVersion.PREFIX + "/authz/tokenbased/" + app.getId());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.CAS)) {
            modelAndView = WebContext.forward(ApiVersion.PREFIX + "/authz/cas/" + app.getId());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.JWT)) {
            modelAndView = WebContext.forward(ApiVersion.PREFIX + "/authz/jwt/" + app.getId());
        } else if (app.getProtocol().equalsIgnoreCase(ConstsProtocols.BASIC)) {
            modelAndView = WebContext.redirect(app.getLoginUrl());
        }

        _logger.debug("redirect to view {}", modelAndView.getViewName());

        return modelAndView;
    }

    @GetMapping(ApiVersion.PREFIX + "/authz/refused")
    public ModelAndView refused() {
        Apps app = (Apps) WebContext.getAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP);
        return applicationAccessRefusedView(app);
    }

}
