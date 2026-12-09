package cn.tolim.brainid.application.core.context;

import java.util.Map;

public interface ApplicationContext {

  String getAppId();

  String getClientId();

  String getAppCode();

  String getAppTemplate();

  Map<String, Object> getConfig();
}
