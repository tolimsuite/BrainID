package cn.tolim.brainid.protocol.form;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;

public class InMemoryFormAuthorizationService extends AbstractFormAuthorizationService {

  public InMemoryFormAuthorizationService(ApplicationServiceLoader applicationServiceLoader) {
    super(applicationServiceLoader);
  }
}
