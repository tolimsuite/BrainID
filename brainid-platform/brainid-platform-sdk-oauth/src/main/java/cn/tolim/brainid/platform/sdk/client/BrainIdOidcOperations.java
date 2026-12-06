package cn.tolim.brainid.platform.sdk.client;

import cn.tolim.brainid.platform.sdk.oidc.model.OidcAuthorizationRequest;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcIdToken;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcTokenSet;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcUserInfo;

import java.net.URI;

public interface BrainIdOidcOperations {

    String authorizationUrl(OidcAuthorizationRequest request);

    OidcTokenSet exchangeCode(String code, String codeVerifier, URI redirectUri);

    OidcTokenSet refresh(String refreshToken);

    OidcUserInfo userInfo(String accessToken);

    OidcIdToken verifyIdToken(String idToken, String expectedNonce);

    void revoke(String token, String tokenTypeHint);

    URI endSessionUrl(String idToken, URI postLogoutRedirectUri, String state);
}
