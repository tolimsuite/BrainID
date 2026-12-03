package cn.tolim.brainid.communal.data.account.service;

import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.cnf.entity.CnfPasswordPolicy;

public interface PasswordPolicyValidatorService {

    public CnfPasswordPolicy getPasswordPolicy();

    public boolean validator(ChangePassword changePassword);

    public String generateRandomPassword();
}
