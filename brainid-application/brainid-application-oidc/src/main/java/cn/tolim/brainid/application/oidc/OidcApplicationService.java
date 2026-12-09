package cn.tolim.brainid.application.oidc;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.oidc.model.OidcProtocolConfig;

public interface OidcApplicationService extends ApplicationService {

  OidcProtocolConfig getProtocolConfig(String appCode);
}
