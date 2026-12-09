package cn.tolim.brainid.identitysource.core;

import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.support.exception.BrainIdException;
import jakarta.servlet.http.HttpServletRequest;

public interface IdentitySource<T extends IdentitySourceConfig> {

  String getId();

  String getName();

  T getConfig();

  void sync(TriggerType triggerType);

  default Object event(HttpServletRequest request, String body) {
    throw new BrainIdException("Not implemented yet");
  }
}
