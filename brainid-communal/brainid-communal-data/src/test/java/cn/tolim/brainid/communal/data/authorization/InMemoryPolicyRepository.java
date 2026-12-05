package cn.tolim.brainid.communal.data.authorization;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

class InMemoryPolicyRepository implements PolicyRepository {

    private final List<PolicyRule> rules = new ArrayList<>();

    void add(PolicyRule rule) {
        rules.add(rule);
    }

    List<PolicyRule> rules() {
        return List.copyOf(rules);
    }

    @Override
    public List<PolicyRule> findByPtype(String instId, String ptype) {
        return rules.stream()
                .filter(rule -> rule.instId().equals(instId) && rule.ptype().equals(ptype))
                .toList();
    }

    @Override
    public PolicyRule findById(String instId, String id) {
        return rules.stream()
                .filter(rule -> rule.instId().equals(instId) && rule.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    @Override
    public PolicyRule insert(String instId, PolicyDefinition definition, String createdBy) {
        PolicyRule rule = new PolicyRule(UUID.randomUUID().toString(), instId,
                definition.ptype(), definition.v0(), definition.v1(), definition.v2(),
                definition.v3(), definition.v4(), definition.v5(),
                definition.conditionExpr(), createdBy, null);
        rules.add(rule);
        return rule;
    }

    @Override
    public boolean delete(String instId, String id) {
        return rules.removeIf(rule -> rule.instId().equals(instId) && rule.id().equals(id));
    }
}