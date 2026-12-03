package cn.tolim.brainid.communal.protocol.oauth20.provider.implicit;

import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;

@SuppressWarnings("serial")
public class ImplicitTokenRequest extends TokenRequest {

    private OAuth2Request oauth2Request;

    public ImplicitTokenRequest(TokenRequest tokenRequest, OAuth2Request oauth2Request) {
        super(tokenRequest.getRequestParameters(), tokenRequest.getClientId(), tokenRequest.getScope(), tokenRequest.getGrantType());
        this.oauth2Request = oauth2Request;
    }

    public OAuth2Request getOAuth2Request() {
        return oauth2Request;
    }

}
