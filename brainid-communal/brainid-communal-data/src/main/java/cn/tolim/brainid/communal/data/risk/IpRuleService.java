package cn.tolim.brainid.communal.data.risk;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Service
public class IpRuleService {

    private static final Duration CACHE_TTL = Duration.ofSeconds(30);

    private final IpRuleStore ipRuleStore;
    private final Cache<String, List<ParsedRule>> enabledRules = Caffeine.newBuilder()
            .expireAfterWrite(CACHE_TTL)
            .build();

    public IpRuleService(IpRuleStore ipRuleStore) {
        this.ipRuleStore = ipRuleStore;
    }

    public boolean isAllowed(String instId, String clientIp) {
        List<ParsedRule> rules = enabledRules.get(cacheKey(instId),
                key -> ipRuleStore.findEnabled(instId).stream()
                        .map(rule -> new ParsedRule(rule, CidrMatcher.parse(rule.cidr())))
                        .toList());
        if (rules.isEmpty()) {
            return true;
        }
        byte[] address = clientAddress(clientIp);
        boolean allowListPresent = rules.stream()
                .anyMatch(rule -> rule.rule().ruleType() == IpRuleType.ALLOW);
        boolean allowed = !allowListPresent;
        for (ParsedRule rule : rules) {
            if (!rule.cidr().matches(address)) {
                continue;
            }
            if (rule.rule().ruleType() == IpRuleType.DENY) {
                return false;
            }
            allowed = true;
        }
        return allowed;
    }

    public IpRule create(String instId, String name, IpRuleType ruleType, String cidr,
                         int status, String description, String createdBy) {
        String normalizedCidr = requireCidr(cidr);
        String id = WebContext.genId();
        ipRuleStore.insert(new IpRule(id, instId, name, ruleType, normalizedCidr, status,
                description, createdBy, null));
        enabledRules.invalidateAll();
        return find(id, instId);
    }

    public IpRule update(String id, String instId, String name, IpRuleType ruleType,
                         String cidr, int status, String description) {
        find(id, instId);
        String normalizedCidr = requireCidr(cidr);
        boolean updated = ipRuleStore.update(new IpRule(id, instId, name, ruleType,
                normalizedCidr, status, description, null, null));
        if (!updated) {
            throw new NotFoundException("IP_RULE_NOT_FOUND", "IP rule was not found");
        }
        enabledRules.invalidateAll();
        return find(id, instId);
    }

    public void delete(String id, String instId) {
        if (!ipRuleStore.delete(id, instId)) {
            throw new NotFoundException("IP_RULE_NOT_FOUND", "IP rule was not found");
        }
        enabledRules.invalidateAll();
    }

    public IpRule find(String id, String instId) {
        return ipRuleStore.find(id, instId)
                .orElseThrow(() -> new NotFoundException(
                        "IP_RULE_NOT_FOUND", "IP rule was not found"));
    }

    private String requireCidr(String cidr) {
        try {
            CidrMatcher.parse(cidr);
            return cidr.trim();
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("IP_RULE_CIDR_INVALID",
                    "CIDR is not a valid IPv4 or IPv6 range: " + cidr, exception);
        }
    }

    private static String cacheKey(String instId) {
        return instId == null ? "" : instId;
    }

    private static byte[] clientAddress(String clientIp) {
        try {
            return CidrMatcher.clientBytes(clientIp);
        } catch (IllegalArgumentException exception) {
            // A forwarded host name is a possible header value and cannot match a CIDR.
            return null;
        }
    }

    private record ParsedRule(IpRule rule, CidrMatcher.Cidr cidr) {
    }
}