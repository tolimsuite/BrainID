package cn.tolim.brainid.communal.protocol.oauth20.par;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.dpop.DpopProofValidator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.authentication.EndpointClientAuthenticator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "OAuth 2.0 推送授权请求")
@ConditionalOnProtocolEndpoints
@RestController
public class PushedAuthorizationRequestEndpoint {

    private final EndpointClientAuthenticator clientAuthenticator;
    private final ClientDetailsService clientDetailsService;
    private final ParService parService;
    private final DpopProofValidator dpopProofValidator;

    public PushedAuthorizationRequestEndpoint(
            EndpointClientAuthenticator clientAuthenticator,
            @Qualifier("oauth20JdbcClientDetailsService") ClientDetailsService clientDetailsService,
            ParService parService,
            DpopProofValidator dpopProofValidator) {
        this.clientAuthenticator = clientAuthenticator;
        this.clientDetailsService = clientDetailsService;
        this.parService = parService;
        this.dpopProofValidator = dpopProofValidator;
    }

    @Operation(summary = "OAuth 2.0 推送授权请求", description = "RFC 9126 pushed authorization request", method = "POST")
    @PostMapping(OAuth2Constants.ENDPOINT.ENDPOINT_PAR)
    public ResponseEntity<ParViews.Pushed> push(
            @RequestParam Map<String, String> parameters,
            HttpServletRequest request) {
        String clientId = clientAuthenticator.authenticate(request);
        ClientDetails client = clientDetailsService.loadClientByClientId(clientId, true);
        dpopProofValidator.validate(request, client);
        return ResponseEntity.status(HttpStatus.CREATED).body(parService.push(client, parameters));
    }
}