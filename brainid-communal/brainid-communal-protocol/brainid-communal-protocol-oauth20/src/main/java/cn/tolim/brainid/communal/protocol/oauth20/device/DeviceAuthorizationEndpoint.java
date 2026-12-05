package cn.tolim.brainid.communal.protocol.oauth20.device;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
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

@Tag(name = "OAuth 2.0 设备授权")
@ConditionalOnProtocolEndpoints
@RestController
public class DeviceAuthorizationEndpoint {

    private final EndpointClientAuthenticator clientAuthenticator;
    private final ClientDetailsService clientDetailsService;
    private final DeviceCodeService deviceCodeService;
    private final DpopProofValidator dpopProofValidator;
    private final ApplicationConfig applicationConfig;

    public DeviceAuthorizationEndpoint(
            EndpointClientAuthenticator clientAuthenticator,
            @Qualifier("oauth20JdbcClientDetailsService") ClientDetailsService clientDetailsService,
            DeviceCodeService deviceCodeService,
            DpopProofValidator dpopProofValidator,
            @Qualifier("applicationConfig") ApplicationConfig applicationConfig) {
        this.clientAuthenticator = clientAuthenticator;
        this.clientDetailsService = clientDetailsService;
        this.deviceCodeService = deviceCodeService;
        this.dpopProofValidator = dpopProofValidator;
        this.applicationConfig = applicationConfig;
    }

    @Operation(summary = "OAuth 2.0 设备授权请求", description = "RFC 8628 device_authorization", method = "POST")
    @PostMapping(OAuth2Constants.ENDPOINT.ENDPOINT_DEVICE_AUTHORIZATION)
    public DeviceViews.AuthorizationResponse authorize(
            @RequestParam Map<String, String> parameters,
            HttpServletRequest request) {
        String clientId = clientAuthenticator.authenticate(request);
        ClientDetails client = clientDetailsService.loadClientByClientId(clientId, true);
        dpopProofValidator.validate(request, client);

        Set<String> scopes = OAuth2Utils.parseParameterList(
                parameters.get(OAuth2Constants.PARAMETER.SCOPE));
        DeviceViews.Authorization authorization = deviceCodeService.grant(client, scopes);

        String verificationUri = applicationConfig.getAuthzUri()
                + ApiVersion.PREFIX + "/sign/device";
        String verificationUriComplete = verificationUri
                + "?user_code=" + authorization.userCode();
        return new DeviceViews.AuthorizationResponse(
                authorization.deviceCode(),
                authorization.userCode(),
                verificationUri,
                verificationUriComplete,
                authorization.expiresIn(),
                authorization.interval());
    }
}