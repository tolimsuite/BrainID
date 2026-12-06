package cn.tolim.brainid.sso.federation.saml;

public interface UpstreamSamlIdpRepository {

    UpstreamSamlIdp findEnabled(String id);
}