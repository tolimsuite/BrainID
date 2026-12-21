package cn.tolim.brainid.uc.service;

import cn.tolim.brainid.application.core.AppAccount;
import cn.tolim.brainid.uc.pojo.request.AppAccountRequest;
import java.util.List;

public interface AppAccountService {

  Boolean createAppAccount(AppAccountRequest param);

  Boolean deleteAppAccount(String id);

  List<AppAccount> getAppAccountList(String appId);

  Boolean updateAppAccountDefault(String id, Boolean defaulted);
}
