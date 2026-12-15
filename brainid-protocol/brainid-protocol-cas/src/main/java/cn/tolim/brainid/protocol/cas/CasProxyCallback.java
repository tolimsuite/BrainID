package cn.tolim.brainid.protocol.cas;

public interface CasProxyCallback {

  boolean validate(String pgtUrl, String pgtId, String pgtIou);
}
