package cn.tolim.brainid.communal.data.cnf.service;

import cn.tolim.brainid.communal.data.cnf.entity.CnfPasswordPolicy;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;
import org.passay.rule.Rule;

import java.util.List;

public interface CnfPasswordPolicyService extends IJpaService<CnfPasswordPolicy, String> {

    public CnfPasswordPolicy getPasswordPolicy();

    public List<Rule> getPasswordPolicyRuleList();

    public void buildTipMessage(CnfPasswordPolicy passwordPolicy);
}
