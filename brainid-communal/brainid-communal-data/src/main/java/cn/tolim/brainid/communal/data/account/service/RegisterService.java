package cn.tolim.brainid.communal.data.account.service;

import cn.tolim.brainid.communal.data.account.entity.Register;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface RegisterService extends IJpaService<Register, String> {

    public UserInfo findByEmail(String email);

}
