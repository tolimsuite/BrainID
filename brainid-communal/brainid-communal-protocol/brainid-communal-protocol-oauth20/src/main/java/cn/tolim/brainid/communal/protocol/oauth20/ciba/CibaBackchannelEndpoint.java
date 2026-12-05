package cn.tolim.brainid.communal.protocol.oauth20.ciba;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.OAuth2Utils;
import cn.tolim.brainid.communal.protocol.oauth20.dpop.DpopProofValidator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.authentication.EndpointClientAuthenticator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;

@Tag(name = "OAuth 2.0 客户端发起认证")
@ConditionalOnProtocolEndpoints
@RestController
public class CibaBackchannelEndpoint {

    private final EndpointClientAuthenticator clientAuthenticator;
    private final ClientDetailsService clientDetailsService;
    private final CibaService cibaService;
    private final DpopProofValidator dpopProofValidator;

    public CibaBackchannelEndpoint(
            EndpointClientAuthenticator clientAuthenticator,
            @Qualifier("oauth20JdbcClientDetailsService") ClientDetailsService clientDetailsService,
            CibaService cibaService,
            DpopProofValidator dpopProofValidator) {
        this.clientAuthenticator = clientAuthenticator;
        this.clientDetailsService = clientDetailsService;
        this.cibaService = cibaService;
        this.dpopProofValidator = dpopProofValidator;
    }

    @Operation(summary = "OpenID CIBA 回通道认证请求", description = "backchannel_authentication", method = "POST")
    @PostMapping(OAuth2Constants.ENDPOINT.ENDPOINT_BACKCHANNEL_AUTHENTICATION)
    public CibaViews.BackchannelResponse authenticate(
            @RequestParam Map<String, String> parameters,
            HttpServletRequest request) {
        String clientId = clientAuthenticator.authenticate(request);
        ClientDetails client = clientDetailsService.loadClientByClientId(clientId, true);
        dpopProofValidator.validate(request, client);

        Set<String> scopes = OAuth2Utils.parseParameterList(
                parameters.get(OAuth2Constants.PARAMETER.SCOPE));
        CibaViews.Backchannel backchannel = cibaService.authenticate(
                client,
                parameters.get(OAuth2Constants.PARAMETER.LOGIN_HINT),
                scopes,
                parameters.get(OAuth2Constants.PARAMETER.BINDING_MESSAGE));
        return new CibaViews.BackchannelResponse(
                backchannel.authReqId(),
                backchannel.expiresIn(),
                backchannel.interval(),
                backchannel.bindingMessage());
    }
}