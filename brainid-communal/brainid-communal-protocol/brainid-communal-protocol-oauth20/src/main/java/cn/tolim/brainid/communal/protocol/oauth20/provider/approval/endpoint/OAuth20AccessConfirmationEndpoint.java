package cn.tolim.brainid.communal.protocol.oauth20.provider.approval.endpoint;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.provider.AuthorizationRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.Approval;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.Approval.ApprovalStatus;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.ApprovalStore;
import io.swagger.v3.oas.annotations.Operation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@ConditionalOnProtocolEndpoints
@Controller
public class OAuth20AccessConfirmationEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(OAuth20AccessConfirmationEndpoint.class);

    @Autowired
    protected AppsService appsService;
    @Autowired
    protected MomentaryService momentaryService;
    @Autowired
    protected ApplicationConfig applicationConfig;
    @Autowired
    @Qualifier("oauth20UserApprovalHandler")
    OAuth20UserApprovalHandler oauth20UserApprovalHandler;
    @Autowired
    AuthTokenService authTokenService;
    @Autowired
    @Qualifier("oauth20JdbcClientDetailsService")
    private ClientDetailsService clientDetailsService;
    @Autowired
    @Qualifier("oauth20ApprovalStore")
    private ApprovalStore approvalStore;

    @Value("${brainid.server.uc.uri:}")
    private String ucUri;

    @Operation(summary = "渲染 OAuth 2.0 授权确认页面")
    @RequestMapping(OAuth2Constants.ENDPOINT.ENDPOINT_APPROVAL_CONFIRM)
    public ModelAndView getAccessConfirmation(
            @RequestParam Map<String, Object> model, @CurrentUser UserInfo currentUser) {
        try {
            AuthorizationRequest clientAuth =
                    (AuthorizationRequest) momentaryService.get(currentUser.getSessionId(), "authorizationRequest");
            ClientDetails client = clientDetailsService.loadClientByClientId(clientAuth.getClientId(), true);
            model.put("oauth_approval", authTokenService.genRandomJwt());
            model.put("auth_request", clientAuth);
            model.put("client", clientView(client));
            model.put("oauth_version", "oauth 2.0");
            Map<String, String> scopes = new LinkedHashMap<>();
            for (String scope : clientAuth.getScope()) {
                scopes.put(OAuth2Constants.PARAMETER.SCOPE_PREFIX + scope, "false");
            }
            String principal = AuthorizationUtils.getPrincipal().getUsername();
            for (Approval approval : approvalStore.getApprovals(principal, client.getClientId())) {
                if (clientAuth.getScope().contains(approval.getScope())) {
                    scopes.put(OAuth2Constants.PARAMETER.SCOPE_PREFIX + approval.getScope(),
                            approval.getStatus() == ApprovalStatus.APPROVED ? "true" : "false");
                }
            }

            model.put("scopes", scopes);

            if (!model.containsKey(OAuth2Constants.PARAMETER.APPROVAL_PROMPT)) {
                model.put(OAuth2Constants.PARAMETER.APPROVAL_PROMPT, client.getApprovalPrompt());
            }
        } catch (Exception e) {
            _logger.debug("OAuth Access Confirmation process error.", e);
        }

        ModelAndView modelAndView = new ModelAndView("authorize/oauth_access_confirmation");
        _logger.trace("Confirmation details for keys {}", model.keySet());

        model.put("authorizeApproveUri", (ucUri == null || ucUri.isBlank()
                ? applicationConfig.getFrontendUri()
                : ucUri) + "/oauth2/approve");
        model.put("approvalAction", OAuth2Constants.ENDPOINT.ENDPOINT_AUTHORIZE + "/approval");

        modelAndView.addObject("model", model);
        return modelAndView;
    }

    @Operation(summary = "查询 OAuth 2.0 授权确认信息")
    @RequestMapping(OAuth2Constants.ENDPOINT.ENDPOINT_APPROVAL_CONFIRM + "/get/{oauth_approval}")
    @ResponseBody
    public Message<Map<String, Object>> getAccess(
            @PathVariable("oauth_approval") String oauthApproval,
            @CurrentUser UserInfo currentUser) {
        Map<String, Object> model = new HashMap<>();
        if (authTokenService.validateJwtToken(oauthApproval)) {
            try {
                AuthorizationRequest clientAuth =
                        (AuthorizationRequest) momentaryService.get(currentUser.getSessionId(), "authorizationRequest");
                ClientDetails client = clientDetailsService.loadClientByClientId(clientAuth.getClientId(), true);

                Apps app = appsService.get(client.getClientId(), true);
                app.transIconBase64();

                model.put("auth_request", clientAuth);
                model.put("client", clientView(client));
                model.put("clientId", clientAuth.getClientId());
                model.put("appName", app.getAppName());
                model.put("iconBase64", app.getIconBase64());
                model.put("oauth_version", "oauth 2.0");
                Map<String, String> scopes = new LinkedHashMap<>();
                for (String scope : clientAuth.getScope()) {
                    scopes.put(OAuth2Constants.PARAMETER.SCOPE_PREFIX + scope, "false");
                }
                String principal = AuthorizationUtils.getPrincipal().getUsername();
                for (Approval approval : approvalStore.getApprovals(principal, client.getClientId())) {
                    if (clientAuth.getScope().contains(approval.getScope())) {
                        scopes.put(OAuth2Constants.PARAMETER.SCOPE_PREFIX + approval.getScope(),
                                approval.getStatus() == ApprovalStatus.APPROVED ? "true" : "false");
                    }
                }

                model.put("scopes", scopes);

                if (!model.containsKey(OAuth2Constants.PARAMETER.APPROVAL_PROMPT)) {
                    model.put(OAuth2Constants.PARAMETER.APPROVAL_PROMPT, client.getApprovalPrompt());
                }
            } catch (Exception e) {
                _logger.debug("OAuth Access Confirmation process error.", e);
            }

            _logger.trace("Confirmation details for keys {}", model.keySet());
        }
        return new Message<>(model);
    }

    @RequestMapping(OAuth2Constants.ENDPOINT.ENDPOINT_ERROR)
    public String handleError(Map<String, Object> model) throws Exception {
        model.put("message", "There was a problem with the OAuth2 protocol");
        return "oauth_error";
    }

    static Map<String, Object> clientView(ClientDetails client) {
        Map<String, Object> view = new HashMap<>();
        view.put("client_id", client.getClientId());
        return view;
    }
}
