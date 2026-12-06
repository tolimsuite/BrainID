package cn.tolim.brainid.sso.kerberos;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

import java.util.List;

public interface KerberosUserDirectory {

    List<UserInfo> findByAccount(String account);
}