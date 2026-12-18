package cn.tolim.brainid.mgt.service.account;

import cn.tolim.brainid.mgt.pojo.update.account.UserMergeParam;

public interface UserMergeService {

  Boolean mergeUser(UserMergeParam param);
}

