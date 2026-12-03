package cn.tolim.brainid.communal.data.account.service;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface AccountsService extends IJpaService<Accounts, String> {

    public boolean updateStatus(Accounts accounts);

    public boolean remove(String id);

    public List<Accounts> queryByAppIdAndAccount(String appId, String relatedUsername);

}
