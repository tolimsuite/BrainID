package cn.tolim.brainid.communal.protocol.oauth20.provider.implicit;

import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;

@Deprecated
public interface ImplicitGrantService {

    public void store(OAuth2Request originalRequest, TokenRequest tokenRequest);

    public OAuth2Request remove(TokenRequest tokenRequest);

}
