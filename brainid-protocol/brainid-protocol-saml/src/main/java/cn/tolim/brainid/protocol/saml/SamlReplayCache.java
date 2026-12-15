package cn.tolim.brainid.protocol.saml;

public interface SamlReplayCache {

  boolean markProcessed(String appId, String requestId);
}
