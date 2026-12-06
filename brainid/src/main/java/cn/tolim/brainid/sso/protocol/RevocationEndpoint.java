package cn.tolim.brainid.sso.protocol;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.http.AuthorizationHeader;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProtocolEndpoints
public class RevocationEndpoint {

    private static final String ENDPOINT =
            ApiVersion.PREFIX + "/authz/oauth/v20/revoke";

    private final ProviderManager clientAuthenticationManager;
    private final DefaultTokenServices tokenServices;

    public RevocationEndpoint(
            @Qualifier("oauth20ClientAuthenticationManager")
            ProviderManager clientAuthenticationManager,
            @Qualifier("oauth20TokenServices")
            DefaultTokenServices tokenServices) {
        this.clientAuthenticationManager = clientAuthenticationManager;
        this.tokenServices = tokenServices;
    }

    @Operation(summary = "撤销 OAuth 2.0 令牌")
    @PostMapping(ENDPOINT)
    public ResponseEntity<RevocationResponse> revoke(
            @RequestParam("token") String token,
            @RequestParam(value = "token_type_hint", required = false) String tokenTypeHint,
            @RequestParam(value = "client_id", required = false) String clientId,
            HttpServletRequest request) {
        if (!StringUtils.hasText(token)) {
            return ResponseEntity.badRequest()
                    .body(RevocationResponse.error("invalid_request"));
        }
        try {
            String authenticatedClient = authenticateClient(request);
            if (StringUtils.hasText(clientId)
                    && !authenticatedClient.equals(clientId)) {
                return clientAuthenticationFailed();
            }
            tokenServices.revokeToken(token, authenticatedClient);
            return ResponseEntity.ok(RevocationResponse.success());
        } catch (AuthenticationException | IllegalArgumentException exception) {
            return clientAuthenticationFailed();
        }
    }

    private String authenticateClient(HttpServletRequest request) {
        String authorization = AuthorizationHeaderUtils.resolveBearer(request);
        if (!StringUtils.hasText(authorization)
                || !AuthorizationHeaderUtils.isBasic(authorization)) {
            throw new BadCredentialsException("Client authentication is required");
        }
        AuthorizationHeader header;
        try {
            header = AuthorizationHeaderUtils.resolve(authorization);
        } catch (RuntimeException exception) {
            throw new BadCredentialsException("Invalid client credentials", exception);
        }
        if (!StringUtils.hasText(header.getUsername())
                || header.getCredential() == null) {
            throw new BadCredentialsException("Invalid client credentials");
        }
        Authentication authentication = clientAuthenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        header.getUsername(), header.getCredential()));
        if (authentication == null
                || !authentication.isAuthenticated()
                || !StringUtils.hasText(authentication.getName())) {
            throw new BadCredentialsException("Client authentication failed");
        }
        return authentication.getName();
    }

    private ResponseEntity<RevocationResponse> clientAuthenticationFailed() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"oauth\"")
                .body(RevocationResponse.error("invalid_client"));
    }

    public record RevocationResponse(String error, String errorDescription) {

        static RevocationResponse success() {
            return new RevocationResponse(null, null);
        }

        static RevocationResponse error(String code) {
            return new RevocationResponse(code, "Client authentication failed");
        }
    }
}
