package cn.tolim.brainid.application.jwt;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;

public interface JwtApplicationService extends ApplicationService {

  JwtProtocolConfig getProtocolConfig(String appCode);
}
