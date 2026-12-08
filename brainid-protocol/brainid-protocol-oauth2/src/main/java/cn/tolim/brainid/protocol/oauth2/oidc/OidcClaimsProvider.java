package cn.tolim.brainid.protocol.oauth2.oidc;

import java.util.Map;

public interface OidcClaimsProvider {

    Map<String, Object> claims(String subjectId);
}