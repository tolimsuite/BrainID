package cn.tolim.brainid.federation.saml;

public interface SamlFederationRequestStore {

    void save(SamlFederationRequest request, int ttlSeconds);

    SamlFederationRequest consume(String requestId);
}