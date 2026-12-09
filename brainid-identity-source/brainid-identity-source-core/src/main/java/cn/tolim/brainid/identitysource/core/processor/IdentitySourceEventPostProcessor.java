package cn.tolim.brainid.identitysource.core.processor;

import cn.tolim.brainid.identitysource.core.processor.modal.IdentitySourceEventProcessData;

public interface IdentitySourceEventPostProcessor {

  void process(IdentitySourceEventProcessData<?> data);
}
