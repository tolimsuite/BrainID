package cn.tolim.brainid.sso.federation.oidc;

import java.util.Optional;

public interface FederationOidcIdpRepository {

    Optional<FederationOidcIdp> findActive(String instId, String id);
}