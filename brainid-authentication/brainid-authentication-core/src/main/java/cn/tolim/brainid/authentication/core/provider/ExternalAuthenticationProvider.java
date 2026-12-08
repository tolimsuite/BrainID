package cn.tolim.brainid.authentication.core.provider;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;

public interface ExternalAuthenticationProvider {

    String provider();

    String authorizationUrl(String state, String redirectUri);

    ExternalIdentity authenticate(ExternalAuthenticationRequest request);
}