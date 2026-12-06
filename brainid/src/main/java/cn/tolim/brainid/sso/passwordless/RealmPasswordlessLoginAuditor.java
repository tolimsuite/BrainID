package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;

@Service
public class RealmPasswordlessLoginAuditor implements PasswordlessLoginAuditor {

    private static final String LOGIN_TYPE = "Passwordless";
    private static final String LOGIN_CODE = "xe00000004";

    private final AbstractAuthenticationRealm authenticationRealm;

    public RealmPasswordlessLoginAuditor(AbstractAuthenticationRealm authenticationRealm) {
        this.authenticationRealm = authenticationRealm;
    }

    @Override
    public void recordSignIn(UserInfo user) {
        authenticationRealm.insertLoginHistory(user, LOGIN_TYPE, "", LOGIN_CODE,
                WebConstants.LOGIN_RESULT.SUCCESS);
    }
}