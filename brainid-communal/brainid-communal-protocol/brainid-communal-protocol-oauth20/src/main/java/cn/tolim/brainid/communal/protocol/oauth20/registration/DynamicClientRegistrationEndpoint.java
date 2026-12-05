package cn.tolim.brainid.communal.protocol.oauth20.registration;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Tag(name = "OAuth 2.0 动态客户端注册")
@ConditionalOnProtocolEndpoints
@RestController
public class DynamicClientRegistrationEndpoint {

    private final DynamicClientRegistrationService registrationService;

    public DynamicClientRegistrationEndpoint(DynamicClientRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @Operation(summary = "OAuth 2.0 动态客户端注册",
            description = "RFC 7591 registration; requires brainid.oauth.dcr.enabled and the "
                    + "configured initial access token",
            method = "POST")
    @PostMapping(OAuth2Constants.ENDPOINT.ENDPOINT_REGISTER)
    public ResponseEntity<RegistrationViews.Response> register(
            @RequestBody RegistrationViews.Request request,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false)
            String authorization,
            HttpServletRequest httpRequest) {
        RegistrationViews.Registration registration = registrationService.register(
                request, WebContext.getRequestIpAddress(httpRequest), authorization);
        return ResponseEntity.created(URI.create(registration.location()))
                .body(registration.response());
    }
}