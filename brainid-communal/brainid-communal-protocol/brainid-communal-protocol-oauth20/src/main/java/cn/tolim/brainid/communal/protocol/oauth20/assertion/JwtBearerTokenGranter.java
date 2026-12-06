package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AbstractTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AuthorizationServerTokenServices;
import org.apache.commons.lang3.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

public class JwtBearerTokenGranter extends AbstractTokenGranter {

    private final JwtAssertionService assertionService;

    public JwtBearerTokenGranter(AuthorizationServerTokenServices tokenServices,
                                 ClientDetailsService clientDetailsService,
                                 OAuth2RequestFactory requestFactory,
                                 JwtAssertionService assertionService) {
        super(tokenServices, clientDetailsService, requestFactory,
                OAuth2Constants.PARAMETER.GRANT_TYPE_JWT_BEARER);
        this.assertionService = assertionService;
    }

    @Override
    protected OAuth2Authentication getOAuth2Authentication(ClientDetails client,
                                                           TokenRequest tokenRequest) {
        String assertion = tokenRequest.getRequestParameters().get(OAuth2Constants.PARAMETER.ASSERTION);
        if (StringUtils.isBlank(assertion)) {
            throw new InvalidGrantException("The assertion is missing");
        }
        assertionService.verifyGrantAssertion(client, assertion);

        Map<String, String> parameters = new LinkedHashMap<>(tokenRequest.getRequestParameters());
        parameters.put(OAuth2Constants.PARAMETER.GRANT_TYPE,
                OAuth2Constants.PARAMETER.GRANT_TYPE_JWT_BEARER);
        parameters.remove(OAuth2Constants.PARAMETER.ASSERTION);
        parameters.remove(OAuth2Constants.PARAMETER.CLIENT_ASSERTION);
        parameters.remove(OAuth2Constants.PARAMETER.CLIENT_ASSERTION_TYPE);
        // Client credentials must never be persisted with the stored authentication.
        parameters.remove(OAuth2Constants.PARAMETER.CLIENT_SECRET);

        OAuth2Request storedRequest = new OAuth2Request(
                parameters,
                client.getClientId(),
                client.getAuthorities(),
                true,
                tokenRequest.getScope(),
                client.getResourceIds(),
                null,
                null,
                null,
                null,
                null);
        return new OAuth2Authentication(storedRequest, null);
    }
}