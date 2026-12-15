package cn.tolim.brainid.application.cas;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.application.core.ApplicationService;

public interface CasApplicationService extends ApplicationService {

  CasProtocolConfig getProtocolConfig(String appCode);
}
