package cn.tolim.brainid.application.saml;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;

public interface SamlApplicationService extends ApplicationService {

  SamlProtocolConfig getProtocolConfig(String appCode);
}
