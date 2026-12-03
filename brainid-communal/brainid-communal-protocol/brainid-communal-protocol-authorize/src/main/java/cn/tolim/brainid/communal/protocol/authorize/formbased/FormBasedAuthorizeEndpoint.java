package cn.tolim.brainid.communal.protocol.authorize.formbased;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.core.util.reflect.Instance;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsFormBasedDetailsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AuthorizeBaseEndpoint;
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

@Tag(name = "2-7-FormBased接口文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class FormBasedAuthorizeEndpoint extends AuthorizeBaseEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(FormBasedAuthorizeEndpoint.class);

    @Autowired
    AppsFormBasedDetailsService formBasedDetailsService;

    FormBasedDefaultAdapter defaultFormBasedAdapter = new FormBasedDefaultAdapter();

    @Operation(summary = "FormBased认证地址接口", description = "参数应用ID", method = "GET")
    @GetMapping(ApiVersion.PREFIX + "/authz/formbased/{id}")
    public ModelAndView authorize(
            HttpServletRequest request,
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {

        AppsFormBasedDetails formBasedDetails = formBasedDetailsService.get(id, true);
        _logger.debug("formBasedDetails {}", formBasedDetails);
        Apps application = getApp(id);
        if (!canAccessApplication(application)) {
            return applicationAccessRefusedView(application);
        }
        formBasedDetails.setAdapter(application.getAdapter());
        formBasedDetails.setIsAdapter(application.getIsAdapter());
        ModelAndView modelAndView = null;

        Accounts account = getAccounts(formBasedDetails, currentUser);
        _logger.debug("Resolved form-based account for app {} and user {}",
                id, currentUser.getId());

        if (account == null) {
            return initCredentialView(id, ApiVersion.PREFIX + "/authz/formbased/" + id);
        } else {
            modelAndView = new ModelAndView();

            AbstractAuthorizeAdapter adapter;

            if (ConstsBoolean.isTrue(formBasedDetails.getIsAdapter())) {
                Object formBasedAdapter = Instance.newInstance(formBasedDetails.getAdapter());
                adapter = (AbstractAuthorizeAdapter) formBasedAdapter;
            } else {
                FormBasedDefaultAdapter formBasedDefaultAdapter = new FormBasedDefaultAdapter();
                adapter = (AbstractAuthorizeAdapter) formBasedDefaultAdapter;
            }
            adapter.setPrincipal(AuthorizationUtils.getPrincipal());
            adapter.setApp(formBasedDetails);
            adapter.setAccount(account);

            modelAndView = adapter.authorize(modelAndView);
        }

        _logger.debug("FormBased View Name {}", modelAndView.getViewName());

        return modelAndView;
    }
}
