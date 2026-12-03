package cn.tolim.brainid.communal.protocol.oauth20.provider;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;

import java.util.Map;

public interface OAuth2RequestFactory {

    AuthorizationRequest createAuthorizationRequest(Map<String, String> authorizationParameters);

    OAuth2Request createOAuth2Request(AuthorizationRequest request);

    OAuth2Request createOAuth2Request(ClientDetails client, TokenRequest tokenRequest);

    TokenRequest createTokenRequest(Map<String, String> requestParameters, ClientDetails authenticatedClient);

    TokenRequest createTokenRequest(AuthorizationRequest authorizationRequest, String grantType);

}
