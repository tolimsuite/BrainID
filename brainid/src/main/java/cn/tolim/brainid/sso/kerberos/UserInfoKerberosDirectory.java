package cn.tolim.brainid.sso.kerberos;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;

import java.sql.Types;
import java.util.List;

public final class UserInfoKerberosDirectory implements KerberosUserDirectory {

    private static final String ACCOUNT_FILTER =
            "where lower(windowsaccount) = ? or lower(username) = ?";
    private static final int[] ARGUMENT_TYPES = {Types.VARCHAR, Types.VARCHAR};

    private final UserInfoService userInfoService;

    public UserInfoKerberosDirectory(UserInfoService userInfoService) {
        this.userInfoService = userInfoService;
    }

    @Override
    public List<UserInfo> findByAccount(String account) {
        return userInfoService.find(ACCOUNT_FILTER,
                new Object[]{account, account}, ARGUMENT_TYPES);
    }
}