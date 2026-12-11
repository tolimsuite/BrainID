package cn.tolim.brainid.identitysource.core;

import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;

public interface IdentitySource<T extends IdentitySourceConfig> {

  String getId();

  String getName();

  T getConfig();

  void sync(TriggerType triggerType);

  default Object event(HttpServletRequest request, String body) {
    throw new BrainIdException(Messages.get("error.identity_source.not_implemented"));
  }
}
