package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.util.text.StringGenerator;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.DefaultOAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.*;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.OAuth2Utils;
import cn.tolim.brainid.communal.protocol.oauth20.dpop.DpopProofValidator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestValidator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.request.DefaultOAuth2RequestValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.*;

@Tag(name = "OAuth 2.0 认证")
@ConditionalOnProtocolEndpoints
@Controller
public class TokenEndpoint extends AbstractEndpoint {

    private OAuth2RequestValidator oAuth2RequestValidator = new DefaultOAuth2RequestValidator();

    private Set<HttpMethod> allowedRequestMethods = Set.of(HttpMethod.POST);

    private DpopProofValidator dpopProofValidator = DpopProofValidator.disabled();

    @Operation(summary = "OAuth 2.0 获取AccessToken接口", description = "传递参数token等", method = "POST")
    @GetMapping({
            OAuth2Constants.ENDPOINT.ENDPOINT_TOKEN,
            OAuth2Constants.ENDPOINT.ENDPOINT_TENCENT_IOA_TOKEN
    })
    public ResponseEntity<OAuth2AccessToken> getAccessToken(@RequestParam
                                                            Map<String, String> parameters,
                                                            HttpServletRequest request) throws HttpRequestMethodNotSupportedException {
        if (!allowedRequestMethods.contains(HttpMethod.GET)) {
            throw new HttpRequestMethodNotSupportedException("GET");
        }
        return postAccessToken(parameters, request);
    }

    @Operation(summary = "OAuth 2.0 获取AccessToken接口", description = "传递参数token等", method = "POST")
    @PostMapping({
            OAuth2Constants.ENDPOINT.ENDPOINT_TOKEN,
            OAuth2Constants.ENDPOINT.ENDPOINT_TENCENT_IOA_TOKEN
    })
    public ResponseEntity<OAuth2AccessToken> postAccessToken(@RequestParam
                                                             Map<String, String> parameters,
                                                             HttpServletRequest request) throws HttpRequestMethodNotSupportedException {
        OAuth2AccessToken token = null;
        try {
            Object principal = AuthorizationUtils.getAuthentication();

            if (!(principal instanceof Authentication)) {
                throw new InsufficientAuthenticationException(
                        "There is no client authentication. Try adding an appropriate authentication.");
            }

            String clientId = getClientId((Authentication) principal);
            ClientDetails authenticatedClient = getClientDetailsService().loadClientByClientId(clientId, true);
            String dpopThumbprint = dpopProofValidator.validate(request, authenticatedClient);

            TokenRequest tokenRequest = getOAuth2RequestFactory().createTokenRequest(parameters, authenticatedClient);

            if (clientId != null && !"".equals(clientId)) {
                if (!clientId.equals(tokenRequest.getClientId())) {
                    throw new InvalidClientException("Given client ID does not match authenticated client");
                }
            }
            if (authenticatedClient != null) {
                oAuth2RequestValidator.validateScope(tokenRequest, authenticatedClient);
            }
            if (!StringUtils.hasText(tokenRequest.getGrantType())) {
                throw new InvalidRequestException("Missing grant type");
            }
            if (tokenRequest.getGrantType().equals(OAuth2Constants.PARAMETER.GRANT_TYPE_IMPLICIT)) {
                throw new InvalidGrantException("Implicit grant type not supported from token endpoint");
            }

            if (isAuthCodeRequest(parameters)) {
                if (!tokenRequest.getScope().isEmpty()) {
                    logger.debug("Clearing scope of incoming token request");
                    tokenRequest.setScope(Collections.<String>emptySet());
                }
            }

            if (parameters.get(OAuth2Constants.PARAMETER.CODE) != null
                    && !StringGenerator.uuidMatches(parameters.get(OAuth2Constants.PARAMETER.CODE))) {
                throw new InvalidRequestException("The code is not valid format .");
            }

            if (isRefreshTokenRequest(parameters)) {
                tokenRequest.setScope(OAuth2Utils.parseParameterList(parameters.get(OAuth2Constants.PARAMETER.SCOPE)));
            }
            token = getTokenGranter().grant(tokenRequest.getGrantType(), tokenRequest);
            if (token == null) {
                throw new UnsupportedGrantTypeException("Unsupported grant type: " + tokenRequest.getGrantType());
            }
            token = bindDpop(token, dpopThumbprint);
        } catch (OAuth2Exception oauth2Exception) {
            token = new DefaultOAuth2AccessToken(oauth2Exception);
        } catch (InsufficientAuthenticationException authenticationException) {
            token = new DefaultOAuth2AccessToken(new OAuth2Exception(authenticationException.getMessage()));
        }
        return getResponse(token);

    }

    protected String getClientId(Authentication principal) {
        Authentication client = (Authentication) principal;
        if (!client.isAuthenticated()) {
            throw new InsufficientAuthenticationException("The client is not authenticated.");
        }
        String clientId = client.getPrincipal().toString();
        if (client instanceof OAuth2Authentication) {
            clientId = ((OAuth2Authentication) client).getOAuth2Request().getClientId();
        }
        if (client instanceof UsernamePasswordAuthenticationToken) {
            clientId = ((SignPrincipal) client.getPrincipal()).getUsername();
        }
        return clientId;
    }

    private ResponseEntity<OAuth2AccessToken> getResponse(OAuth2AccessToken accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Cache-Control", "no-store");
        headers.set("Pragma", "no-cache");
        return new ResponseEntity<OAuth2AccessToken>(accessToken, headers, HttpStatus.OK);
    }

    private boolean isRefreshTokenRequest(Map<String, String> parameters) {
        return OAuth2Constants.PARAMETER.GRANT_TYPE_REFRESH_TOKEN.equals(parameters.get(OAuth2Constants.PARAMETER.GRANT_TYPE))
                && parameters.get(OAuth2Constants.PARAMETER.GRANT_TYPE_REFRESH_TOKEN) != null;
    }

    private boolean isAuthCodeRequest(Map<String, String> parameters) {
        return OAuth2Constants.PARAMETER.GRANT_TYPE_AUTHORIZATION_CODE.equals(parameters.get(OAuth2Constants.PARAMETER.GRANT_TYPE))
                && parameters.get(OAuth2Constants.PARAMETER.CODE) != null;
    }

    public void setOAuth2RequestValidator(OAuth2RequestValidator oAuth2RequestValidator) {
        this.oAuth2RequestValidator = oAuth2RequestValidator;
    }

    public void setAllowedRequestMethods(Set<HttpMethod> allowedRequestMethods) {
        this.allowedRequestMethods = allowedRequestMethods;
    }

    @Autowired
    public void setDpopProofValidator(DpopProofValidator dpopProofValidator) {
        this.dpopProofValidator = dpopProofValidator;
    }

    private OAuth2AccessToken bindDpop(OAuth2AccessToken token, String thumbprint) {
        if (thumbprint == null || token.getOAuth2Exception() != null) {
            return token;
        }
        DefaultOAuth2AccessToken bound = new DefaultOAuth2AccessToken(token);
        bound.getAdditionalInformation().put(OAuth2Constants.DPOP.CLAIM_CONFIRMATION,
                Map.of(OAuth2Constants.DPOP.CLAIM_THUMBPRINT, thumbprint));
        return bound;
    }

}
