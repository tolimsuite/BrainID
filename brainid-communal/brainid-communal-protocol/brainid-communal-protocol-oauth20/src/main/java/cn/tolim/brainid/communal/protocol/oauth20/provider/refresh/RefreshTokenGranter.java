package cn.tolim.brainid.communal.protocol.oauth20.provider.refresh;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AbstractTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AuthorizationServerTokenServices;

public class RefreshTokenGranter extends AbstractTokenGranter {

    private static final String GRANT_TYPE = "refresh_token";

    public RefreshTokenGranter(AuthorizationServerTokenServices tokenServices, ClientDetailsService clientDetailsService, OAuth2RequestFactory requestFactory) {
        super(tokenServices, clientDetailsService, requestFactory, GRANT_TYPE);
    }

    @Override
    protected OAuth2AccessToken getAccessToken(ClientDetails client, TokenRequest tokenRequest) {
        String refreshToken = tokenRequest.getRequestParameters().get("refresh_token");
        return getTokenServices().refreshAccessToken(refreshToken, tokenRequest);
    }

}
