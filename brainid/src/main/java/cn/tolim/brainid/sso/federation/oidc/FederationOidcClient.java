package cn.tolim.brainid.sso.federation.oidc;

import java.util.Map;

public interface FederationOidcClient {

    TokenResponse exchangeCode(FederationOidcIdp idp, String code, String redirectUri);

    String fetchJwks(String jwksUri);

    Map<String, Object> fetchUserInfo(FederationOidcIdp idp, String accessToken);

    record TokenResponse(String accessToken, String idToken) {
    }
}