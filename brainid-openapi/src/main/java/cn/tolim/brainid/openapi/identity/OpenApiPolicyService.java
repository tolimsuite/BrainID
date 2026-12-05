package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyRule;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class OpenApiPolicyService {

    private final PolicyEngine policyEngine;

    public OpenApiPolicyService(PolicyEngine policyEngine) {
        this.policyEngine = policyEngine;
    }

    @Transactional(readOnly = true)
    public OpenApiPage<PolicyRuleView> list(String instId, String ptype, int page, int size) {
        List<PolicyRule> rules = new ArrayList<>();
        if (StringUtils.isBlank(ptype)) {
            rules.addAll(policyEngine.rules(instId, PolicyRule.TYPE_PERMISSION));
            rules.addAll(policyEngine.rules(instId, PolicyRule.TYPE_GROUPING));
        } else {
            rules.addAll(policyEngine.rules(instId, ptype.trim()));
        }
        int pageNumber = OpenApiPage.pageNumber(page);
        int pageSize = OpenApiPage.pageSize(size);
        long start = Math.min(OpenApiPage.offset(pageNumber, pageSize), rules.size());
        int end = (int) Math.min(start + pageSize, rules.size());
        List<PolicyRuleView> items = rules.subList((int) start, end).stream()
                .map(OpenApiPolicyService::view)
                .toList();
        return OpenApiPage.of(items, pageNumber, pageSize, rules.size());
    }

    @Transactional(readOnly = true)
    public PolicyEnforceResult enforce(String instId, PolicyEnforceRequest request) {
        return new PolicyEnforceResult(policyEngine.enforce(instId, request.sub(),
                request.dom(), request.obj(), request.act(), request.context()));
    }

    private static PolicyRuleView view(PolicyRule rule) {
        return new PolicyRuleView(rule.id(), rule.ptype(), rule.v0(), rule.v1(), rule.v2(),
                rule.v3(), rule.v4(), rule.v5(), rule.conditionExpr(), rule.createdBy(),
                rule.createdDate());
    }
}