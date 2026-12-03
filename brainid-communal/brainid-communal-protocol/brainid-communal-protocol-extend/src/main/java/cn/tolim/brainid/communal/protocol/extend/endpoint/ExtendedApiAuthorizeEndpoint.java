package cn.tolim.brainid.communal.protocol.extend.endpoint;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.core.util.reflect.Instance;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AuthorizeBaseEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

@Tag(name = "2-8-ExtendedApi接口文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class ExtendedApiAuthorizeEndpoint extends AuthorizeBaseEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(ExtendedApiAuthorizeEndpoint.class);

    @Operation(summary = "ExtendedApi认证地址接口", description = "参数应用ID")
    @GetMapping(ApiVersion.PREFIX + "/authz/api/{id}")
    public ModelAndView authorize(
            HttpServletRequest request,
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {

        ModelAndView modelAndView = new ModelAndView("authorize/redirect_sso_submit");
        modelAndView.addObject("errorCode", 0);
        modelAndView.addObject("errorMessage", "");

        Apps apps = getApp(id);
        _logger.debug("{}", apps);
        if (!canAccessApplication(apps)) {
            return applicationAccessRefusedView(apps);
        }
        if (ConstsBoolean.isTrue(apps.getIsAdapter())) {
            _logger.debug("Adapter {}", apps.getAdapter());
            AbstractAuthorizeAdapter adapter = (AbstractAuthorizeAdapter) Instance.newInstance(apps.getAdapter());
            Accounts account = getAccounts(apps, currentUser);
            if (apps.getCredential().equalsIgnoreCase(Apps.CREDENTIALS.USER_DEFINED) && account == null) {
                return initCredentialView(id, ApiVersion.PREFIX + "/authorize/api/" + id);
            }

            adapter.setPrincipal(AuthorizationUtils.getPrincipal());
            adapter.setApp(apps);
            adapter.setAccount(account);

            return adapter.authorize(modelAndView);
        } else {
            _logger.debug("redirect_uri {}", apps.getLoginUrl());
            modelAndView.addObject("redirect_uri", apps.getLoginUrl());
            return modelAndView;
        }

    }
}
