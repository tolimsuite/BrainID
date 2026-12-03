package cn.tolim.brainid.communal.protocol.tokenbased;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.util.reflect.Instance;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsTokenBasedDetailsService;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AuthorizeBaseEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

@Tag(name = "2-6-TokenBased接口文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class TokenBasedAuthorizeEndpoint extends AuthorizeBaseEndpoint {

    static final Logger _logger = LoggerFactory.getLogger(TokenBasedAuthorizeEndpoint.class);
    @Autowired
    AppsTokenBasedDetailsService tokenBasedDetailsService;

    @Autowired
    ApplicationConfig applicationConfig;

    @Operation(summary = "TokenBased认证接口", description = "传递参数应用ID", method = "GET")
    @GetMapping(ApiVersion.PREFIX + "/authz/tokenbased/{id}")
    public ModelAndView authorize(
            HttpServletRequest request,
            HttpServletResponse response,
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        ModelAndView modelAndView = new ModelAndView();

        AppsTokenBasedDetails tokenBasedDetails = null;
        tokenBasedDetails = tokenBasedDetailsService.get(id, true);

        Apps application = getApp(id);
        if (!canAccessApplication(application)) {
            return applicationAccessRefusedView(application);
        }
        tokenBasedDetails.setAdapter(application.getAdapter());
        tokenBasedDetails.setIsAdapter(application.getIsAdapter());

        AbstractAuthorizeAdapter adapter;
        if (ConstsBoolean.isTrue(tokenBasedDetails.getIsAdapter())) {
            adapter = (AbstractAuthorizeAdapter) Instance.newInstance(tokenBasedDetails.getAdapter());
        } else {
            adapter = (AbstractAuthorizeAdapter) new TokenBasedDefaultAdapter();
        }
        adapter.setPrincipal(AuthorizationUtils.getPrincipal());
        adapter.setApp(tokenBasedDetails);

        adapter.generateInfo();

        adapter.encrypt(
                null,
                tokenBasedDetails.getAlgorithmKey(),
                tokenBasedDetails.getAlgorithm());

        if ("POST".equalsIgnoreCase(tokenBasedDetails.getTokenType())) {
            return adapter.authorize(modelAndView);
        } else {
            _logger.debug("Cookie Name : {}", tokenBasedDetails.getCookieName());

            Cookie cookie = new Cookie(tokenBasedDetails.getCookieName(), adapter.serialize());

            Integer maxAge = tokenBasedDetails.getExpires();
            _logger.debug("Cookie Max Age : {} seconds.", maxAge);
            cookie.setMaxAge(maxAge);

            cookie.setPath("/");
            cookie.setDomain(applicationConfig.getBaseDomainName());

            _logger.debug("Sub Domain Name : .{}", applicationConfig.getBaseDomainName());
            response.addCookie(cookie);

            if (tokenBasedDetails.getRedirectUri().indexOf(applicationConfig.getBaseDomainName()) > -1) {
                return WebContext.redirect(tokenBasedDetails.getRedirectUri());
            } else {
                throw new ValidationException(
                        "TOKEN_BASED_REDIRECT_URI_INVALID",
                        "Redirect URI " + tokenBasedDetails.getRedirectUri()
                                + " is not within " + applicationConfig.getBaseDomainName());
            }
        }

    }

}
