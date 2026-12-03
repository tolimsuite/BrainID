package cn.tolim.brainid.communal.data.account.mapper;

import cn.tolim.brainid.communal.data.account.entity.Register;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;


public interface RegisterMapper extends IJpaMapper<Register, String> {


    public List<UserInfo> findByEmail(String email);

}
