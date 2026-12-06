package cn.tolim.brainid.sso.federation.oidc;

import java.io.Serializable;

public record FederationOidcPending(
        String idpId,
        String instId,
        String nonce,
        String codeVerifier,
        String redirectUri) implements Serializable {
}