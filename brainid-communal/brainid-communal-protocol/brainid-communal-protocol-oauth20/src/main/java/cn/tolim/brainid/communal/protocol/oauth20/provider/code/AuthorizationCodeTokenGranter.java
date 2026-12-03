package cn.tolim.brainid.communal.protocol.oauth20.provider.code;

import cn.tolim.brainid.communal.core.constant.protocol.ConstsProtocols;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants.CODE_CHALLENGE_METHOD_TYPE;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.*;
import cn.tolim.brainid.communal.protocol.oauth20.provider.*;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AbstractTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AuthorizationServerTokenServices;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.core.Authentication;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class AuthorizationCodeTokenGranter extends AbstractTokenGranter {

    private static final String GRANT_TYPE = "authorization_code";

    private final AuthorizationCodeServices authorizationCodeServices;

    public AuthorizationCodeTokenGranter(AuthorizationServerTokenServices tokenServices,
                                         AuthorizationCodeServices authorizationCodeServices, ClientDetailsService clientDetailsService, OAuth2RequestFactory requestFactory) {
        super(tokenServices, clientDetailsService, requestFactory, GRANT_TYPE);
        this.authorizationCodeServices = authorizationCodeServices;
    }

    @Override
    protected OAuth2Authentication getOAuth2Authentication(ClientDetails client, TokenRequest tokenRequest) {

        Map<String, String> parameters = tokenRequest.getRequestParameters();
        String authorizationCode = parameters.get(OAuth2Constants.PARAMETER.CODE);
        String redirectUri = parameters.get(OAuth2Constants.PARAMETER.REDIRECT_URI);
        String codeVerifier = parameters.get(OAuth2Constants.PARAMETER.CODE_VERIFIER);

        if (authorizationCode == null) {
            throw new InvalidRequestException("An authorization code must be supplied.");
        }
        logger.trace("consume AuthorizationCode...");
        OAuth2Authentication storedAuth = authorizationCodeServices.consumeAuthorizationCode(authorizationCode);
        if (storedAuth == null) {
            throw new InvalidGrantException("Invalid authorization code");
        }

        OAuth2Request pendingOAuth2Request = storedAuth.getOAuth2Request();
        String redirectUriApprovalParameter =
                pendingOAuth2Request.getRequestParameters().get(
                        OAuth2Constants.PARAMETER.REDIRECT_URI);

        String pendingClientId = pendingOAuth2Request.getClientId();
        String clientId = tokenRequest.getClientId();

        Set<String> redirectUris = client.getRegisteredRedirectUri() == null
                ? Set.of() : client.getRegisteredRedirectUri();
        String effectiveRedirect = redirectUri != null ? redirectUri : redirectUriApprovalParameter;
        if ((effectiveRedirect != null && !redirectUris.contains(effectiveRedirect))
                || (redirectUriApprovalParameter != null
                && !redirectUriApprovalParameter.equals(effectiveRedirect))) {
            throw new RedirectMismatchException("Redirect URI mismatch.");
        }

        if (clientId != null && !clientId.equals(pendingClientId)) {
            throw new InvalidClientException("Client ID mismatch");
        }

        boolean pkceRequired = OAuth2Constants.PKCE_TYPE.PKCE_TYPE_YES
                .equalsIgnoreCase(client.getPkce());
        boolean oauth21 = ConstsProtocols.OAUTH21.equalsIgnoreCase(client.getProtocol());
        String codeChallenge = pendingOAuth2Request.getCodeChallenge();
        logger.debug("client Protocol " + client.getProtocol()
                + ", PKCE support " + pkceRequired);
        if (StringUtils.isNotBlank(codeChallenge)) {
            if (StringUtils.isBlank(codeVerifier)) {
                throw new OAuth2Exception("code_verifier can not null.");
            }

            String method = pendingOAuth2Request.getCodeChallengeMethod();
            if (StringUtils.isBlank(method) || CODE_CHALLENGE_METHOD_TYPE.PLAIN.equalsIgnoreCase(method)) {
                if (!CryptoFacade.constantTimeEquals(codeVerifier, codeChallenge)) {
                    throw new OAuth2Exception("code_verifier not match.");
                }
            } else if (CODE_CHALLENGE_METHOD_TYPE.S256.equalsIgnoreCase(method)) {
                String hashedVerifier = DigestUtils.digestBase64Url(
                        codeVerifier, DigestUtils.Algorithm.SHA256);
                if (!CryptoFacade.constantTimeEquals(hashedVerifier, codeChallenge)) {
                    throw new OAuth2Exception("code_verifier not match.");
                }
            } else {
                throw new InvalidRequestException("Unsupported code_challenge_method.");
            }
        } else if (oauth21 || pkceRequired) {
            throw new OAuth2Exception("code_challenge can not null.");
        }

        Map<String, String> combinedParameters = new HashMap<String, String>(pendingOAuth2Request
                .getRequestParameters());
        combinedParameters.putAll(parameters);

        OAuth2Request finalStoredOAuth2Request = pendingOAuth2Request.createOAuth2Request(combinedParameters);

        Authentication userAuth = storedAuth.getUserAuthentication();

        return new OAuth2Authentication(finalStoredOAuth2Request, userAuth);

    }

}
