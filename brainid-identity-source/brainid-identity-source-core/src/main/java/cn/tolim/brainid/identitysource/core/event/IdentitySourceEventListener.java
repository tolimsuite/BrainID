package cn.tolim.brainid.identitysource.core.event;

public interface IdentitySourceEventListener {

  void register(String id);

  void destroy(String id);

  void sync(String id);
}
