package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

public interface PasswordlessLoginAuditor {

    void recordSignIn(UserInfo user);
}