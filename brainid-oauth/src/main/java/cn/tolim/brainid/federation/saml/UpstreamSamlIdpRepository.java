package cn.tolim.brainid.federation.saml;

public interface UpstreamSamlIdpRepository {

    UpstreamSamlIdp findEnabled(String id);
}