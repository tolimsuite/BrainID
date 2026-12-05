package cn.tolim.brainid.communal.data.risk;

import java.time.Instant;

public record IpRule(
        String id,
        String instId,
        String name,
        IpRuleType ruleType,
        String cidr,
        int status,
        String description,
        String createdBy,
        Instant createdDate) {
}