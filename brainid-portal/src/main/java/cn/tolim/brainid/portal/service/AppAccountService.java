package cn.tolim.brainid.portal.service;

import cn.tolim.brainid.application.core.AppAccount;
import cn.tolim.brainid.portal.pojo.request.AppAccountRequest;
import java.util.List;

public interface AppAccountService {

  Boolean createAppAccount(AppAccountRequest param);

  Boolean deleteAppAccount(String id);

  List<AppAccount> getAppAccountList(String appId);

  Boolean updateAppAccountDefault(String id, Boolean defaulted);
}
