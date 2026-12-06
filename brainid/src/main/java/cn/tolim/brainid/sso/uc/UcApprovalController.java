package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.AuthorizationRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint.AuthorizationEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "UC个人中心")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/oauth/approval")
public class UcApprovalController {

    private final AuthTokenService authTokenService;
    private final MomentaryService momentaryService;
    private final ClientDetailsService clientDetailsService;
    private final AppsService appsService;
    private final AuthorizationEndpoint authorizationEndpoint;

    public UcApprovalController(
            AuthTokenService authTokenService,
            MomentaryService momentaryService,
            @Qualifier("oauth20JdbcClientDetailsService")
            ClientDetailsService clientDetailsService,
            AppsService appsService,
            AuthorizationEndpoint authorizationEndpoint) {
        this.authTokenService = authTokenService;
        this.momentaryService = momentaryService;
        this.clientDetailsService = clientDetailsService;
        this.appsService = appsService;
        this.authorizationEndpoint = authorizationEndpoint;
    }

    @Operation(summary = "OAuth2授权确认详情", operationId = "ucOauthApprovalGet")
    @GetMapping("/{oauthApproval}")
    public UcViews.OauthApprovalView approval(@PathVariable String oauthApproval,
                                              @CurrentUser UserInfo currentUser) {
        if (!authTokenService.validateJwtToken(oauthApproval)) {
            throw new ValidationException("OAUTH_APPROVAL_INVALID",
                    "The authorization confirmation token is invalid or expired");
        }
        AuthorizationRequest clientAuth = (AuthorizationRequest) momentaryService.get(
                currentUser.getSessionId(), "authorizationRequest");
        if (clientAuth == null) {
            throw new NotFoundException("OAUTH_REQUEST_NOT_FOUND",
                    "No pending authorization request was found for this session");
        }
        ClientDetails client = clientDetailsService.loadClientByClientId(
                clientAuth.getClientId(), true);
        Apps app = appsService.get(client.getClientId(), true);
        app.transIconBase64();
        List<String> scopes = clientAuth.getScope() == null
                ? List.of()
                : new ArrayList<>(clientAuth.getScope());
        return new UcViews.OauthApprovalView(
                client.getClientId(),
                app.getAppName(),
                app.getIconBase64(),
                scopes,
                client.getApprovalPrompt());
    }

    @Operation(summary = "提交 OAuth2 授权确认结果")
    @PostMapping("/{oauthApproval}")
    public String submit(@PathVariable String oauthApproval,
                         @RequestBody UcViews.ApprovalSubmit body,
                         @CurrentUser UserInfo currentUser) {
        if (!authTokenService.validateJwtToken(oauthApproval)) {
            throw new ValidationException("OAUTH_APPROVAL_INVALID",
                    "The authorization confirmation token is invalid or expired");
        }
        Map<String, String> approvalParameters = new HashMap<>();
        approvalParameters.put("user_oauth_approval", String.valueOf(body.approved()));
        if (body.approved() && body.scopes() != null) {
            for (String scope : body.scopes()) {
                approvalParameters.put("scope." + scope, "true");
            }
        }
        Message<String> result =
                authorizationEndpoint.authorizeApproveOrDeny(approvalParameters, currentUser);
        if (result.getCode() != Message.SUCCESS || result.getData() == null) {
            throw new ValidationException("OAUTH_APPROVAL_REJECTED",
                    result.getMessage() == null ? "The authorization request was rejected"
                            : result.getMessage());
        }
        return result.getData();
    }
}