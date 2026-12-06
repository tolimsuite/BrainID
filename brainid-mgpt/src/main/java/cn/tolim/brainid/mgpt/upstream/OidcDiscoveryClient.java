package cn.tolim.brainid.mgpt.upstream;

public interface OidcDiscoveryClient {

    OidcDiscoveryDocument discover(String issuer);

    record OidcDiscoveryDocument(
            String authorizationEndpoint,
            String tokenEndpoint,
            String userinfoEndpoint,
            String jwksUri) {
    }
}