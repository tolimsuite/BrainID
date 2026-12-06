package cn.tolim.brainid.sso.federation.saml;

public interface SamlFederationRequestStore {

    void save(SamlFederationRequest request, int ttlSeconds);

    SamlFederationRequest consume(String requestId);
}