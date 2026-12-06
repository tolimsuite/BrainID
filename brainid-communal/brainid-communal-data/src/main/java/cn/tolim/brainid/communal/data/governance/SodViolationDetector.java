package cn.tolim.brainid.communal.data.governance;

import java.util.ArrayList;
import java.util.List;

public final class SodViolationDetector {

    private SodViolationDetector() {
    }

    public static List<SodViolation> detect(List<SodRule> rules, List<EffectiveRoleHolder> holders) {
        List<SodViolation> violations = new ArrayList<>();
        for (SodRule rule : rules) {
            if (!rule.enabled()) {
                continue;
            }
            for (EffectiveRoleHolder holder : holders) {
                if (holder.roleIds().contains(rule.roleA())
                        && holder.roleIds().contains(rule.roleB())) {
                    violations.add(new SodViolation(rule.id(), rule.name(), rule.severity(),
                            holder.userId(), holder.username(), holder.displayName(),
                            rule.roleA(), rule.roleB()));
                }
            }
        }
        return violations;
    }
}