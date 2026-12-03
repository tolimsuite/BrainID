package cn.tolim.brainid.communal.data.account.service.impl;

import cn.tolim.brainid.communal.data.account.entity.Register;
import cn.tolim.brainid.communal.data.account.mapper.RegisterMapper;
import cn.tolim.brainid.communal.data.account.service.RegisterService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class RegisterServiceImpl extends JpaServiceImpl<RegisterMapper, Register, String> implements RegisterService {

    @Override
    public UserInfo findByEmail(String email) {
        List<UserInfo> listUserInfo = getMapper().findByEmail(email);
        return listUserInfo.size() > 0 ? listUserInfo.get(0) : null;
    }

}
