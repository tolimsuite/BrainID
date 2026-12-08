package cn.tolim.brainid.protocol.saml2.service;

import java.util.Optional;

public interface SamlClientDirectory {

    Optional<SamlClient> findByEntityId(String entityId);

    Optional<SamlClient> findByClientId(long clientId);
}