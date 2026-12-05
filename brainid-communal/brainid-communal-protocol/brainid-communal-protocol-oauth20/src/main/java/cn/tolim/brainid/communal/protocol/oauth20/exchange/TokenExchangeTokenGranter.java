package cn.tolim.brainid.communal.protocol.oauth20.exchange;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import cn.tolim.brainid.communal.protocol.oauth20.common.DefaultOAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AbstractTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AuthorizationServerTokenServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.ResourceServerTokenServices;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class TokenExchangeTokenGranter extends AbstractTokenGranter {

    private final ResourceServerTokenServices resourceServerTokenServices;

    private final ClientDetailsService clientDetailsService;

    private final ApplicationAccessGuard applicationAccessGuard;

    public TokenExchangeTokenGranter(AuthorizationServerTokenServices tokenServices,
                                     ResourceServerTokenServices resourceServerTokenServices,
                                     ClientDetailsService clientDetailsService,
                                     OAuth2RequestFactory requestFactory,
                                     ApplicationAccessGuard applicationAccessGuard) {
        super(tokenServices, clientDetailsService, requestFactory,
                OAuth2Constants.PARAMETER.GRANT_TYPE_TOKEN_EXCHANGE);
        this.resourceServerTokenServices = resourceServerTokenServices;
        this.clientDetailsService = clientDetailsService;
        this.applicationAccessGuard = applicationAccessGuard;
    }

    @Override
    protected OAuth2AccessToken getAccessToken(ClientDetails client, TokenRequest tokenRequest) {
        TokenExchangeRequest request = TokenExchangeRequest.from(tokenRequest);
        OAuth2Authentication subject = resourceServerTokenServices.loadAuthentication(request.subjectToken());
        OAuth2Request subjectRequest = subject.getOAuth2Request();
        ClientDetails subjectClient = clientDetailsService.loadClientByClientId(
                subjectRequest.getClientId(), true);
        if (!Objects.equals(subjectClient.getInstId(), client.getInstId())) {
            throw new InvalidGrantException("The subject token belongs to another institution");
        }
        requireApplicationAccess(client, subject);

        Set<String> scopes = new LinkedHashSet<>(tokenRequest.getScope());
        scopes.retainAll(subjectRequest.getScope());

        Map<String, String> parameters = new LinkedHashMap<>(tokenRequest.getRequestParameters());
        parameters.remove(OAuth2Constants.PARAMETER.SUBJECT_TOKEN);
        parameters.remove(OAuth2Constants.PARAMETER.SUBJECT_TOKEN_TYPE);
        parameters.remove(OAuth2Constants.PARAMETER.REQUESTED_TOKEN_TYPE);
        // Client credentials and the subject token must never be persisted with the stored authentication.
        parameters.remove(OAuth2Constants.PARAMETER.CLIENT_SECRET);

        OAuth2Request storedRequest = new OAuth2Request(
                parameters,
                client.getClientId(),
                client.getAuthorities(),
                true,
                scopes,
                client.getResourceIds(),
                null,
                null,
                null,
                null,
                null);
        OAuth2Authentication target =
                new OAuth2Authentication(storedRequest, subject.getUserAuthentication());
        return issuedToken(getTokenServices().createAccessToken(target), request);
    }

    private void requireApplicationAccess(ClientDetails client, OAuth2Authentication subject) {
        Authentication userAuthentication = subject.getUserAuthentication();
        if (userAuthentication == null
                || !(userAuthentication.getPrincipal() instanceof SignPrincipal principal)
                || principal.getUserInfo() == null) {
            return;
        }
        UserInfo user = principal.getUserInfo();
        Set<GrantedAuthority> authorities = new LinkedHashSet<>(userAuthentication.getAuthorities());
        if (!applicationAccessGuard.isAllowed(user.getInstId(), client.getClientId(),
                user.getId(), hasAdministratorRole(authorities))) {
            throw new InvalidGrantException("The user is not allowed to access this application");
        }
    }

    private static OAuth2AccessToken issuedToken(OAuth2AccessToken token, TokenExchangeRequest request) {
        DefaultOAuth2AccessToken issued = new DefaultOAuth2AccessToken(token);
        // RFC 8693 exchanges do not hand out a refresh token for the impersonated subject.
        issued.setRefreshToken(null);
        issued.getAdditionalInformation().put(OAuth2Constants.PARAMETER.ISSUED_TOKEN_TYPE,
                OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN);
        if (StringUtils.isNotBlank(request.audience())) {
            issued.getAdditionalInformation().put(OAuth2Constants.PARAMETER.AUDIENCE, request.audience());
        }
        return issued;
    }
}