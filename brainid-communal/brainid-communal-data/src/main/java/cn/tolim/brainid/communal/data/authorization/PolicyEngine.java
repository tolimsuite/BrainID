package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.config.EditionConfig;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class PolicyEngine {

    public static final String INSTANCE_ADMIN_ROLE = "console:instance_admin";

    public static final String ORG_ADMIN_ROLE = "console:org_admin";

    public static final String PROJECT_ADMIN_ROLE = "console:project_admin";

    private static final Map<String, Object> EMPTY_CONTEXT = Map.of();

    private final PolicyRepository policyRepository;

    private final PolicyModelRepository policyModelRepository;

    private final EditionConfig editionConfig;

    private final Cache<String, PolicySnapshot> snapshotCache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofSeconds(10))
            .maximumSize(1000)
            .build();

    private final Cache<String, Optional<PolicyModelDefinition>> modelCache =
            Caffeine.newBuilder()
                    .expireAfterWrite(Duration.ofSeconds(10))
                    .maximumSize(1000)
                    .build();

    public PolicyEngine(PolicyRepository policyRepository,
                        PolicyModelRepository policyModelRepository,
                        EditionConfig editionConfig) {
        this.policyRepository = policyRepository;
        this.policyModelRepository = policyModelRepository;
        this.editionConfig = editionConfig;
    }

    public boolean enforce(String instId, String subject, String domain, String object,
                           String action, Map<String, Object> context) {
        return decide(instId, subject, domain, object, action, context)
                == PolicyMatcher.Decision.ALLOW;
    }

    public PolicyMatcher.Decision decide(String instId, String subject, String domain,
                                         String object, String action,
                                         Map<String, Object> context) {
        PolicyModelDefinition model = modelDefinition(instId);
        if (model == null) {
            return matcher(instId).decide(subject, domain, object, action,
                    context == null ? EMPTY_CONTEXT : context);
        }
        PolicySnapshot snapshot = snapshot(instId);
        return new PolicyModelMatcher(model, snapshot.permissions(), snapshot.memberships())
                .decide(subject, domain, object, action);
    }

    public boolean enforceForOrg(String instId, String orgId, String subject, String object,
                                 String action, Map<String, Object> context) {
        return decideForOrg(instId, orgId, subject, object, action, context)
                == PolicyMatcher.Decision.ALLOW;
    }

    public PolicyMatcher.Decision decideForOrg(String instId, String orgId, String subject,
                                               String object, String action,
                                               Map<String, Object> context) {
        Map<String, Object> requiredContext = context == null ? EMPTY_CONTEXT : context;
        PolicyMatcher.Decision organization = orgId == null || orgId.isBlank()
                ? PolicyMatcher.Decision.UNDEFINED
                : decide(instId, subject, orgId, object, action, requiredContext);
        PolicyMatcher.Decision institution = decide(instId, subject, instId, object, action,
                requiredContext);
        if (organization == PolicyMatcher.Decision.DENY
                || institution == PolicyMatcher.Decision.DENY) {
            return PolicyMatcher.Decision.DENY;
        }
        return organization == PolicyMatcher.Decision.ALLOW
                || institution == PolicyMatcher.Decision.ALLOW
                ? PolicyMatcher.Decision.ALLOW
                : PolicyMatcher.Decision.UNDEFINED;
    }

    public boolean isInstanceAdmin(String instId, String userId) {
        return hasConsoleRole(instId, userId, INSTANCE_ADMIN_ROLE, instId);
    }

    public Set<String> orgAdminScopes(String instId, String userId) {
        return consoleScopes(instId, userId, ORG_ADMIN_ROLE);
    }

    public Set<String> projectAdminScopes(String instId, String userId) {
        return consoleScopes(instId, userId, PROJECT_ADMIN_ROLE);
    }

    public Set<String> roles(String instId, String subject) {
        return matcher(instId).roles(subject);
    }

    public Set<String> objects(String instId, String subject, String domain) {
        return matcher(instId).objects(subject, domain);
    }

    public Set<String> actions(String instId, String subject, String domain, String object) {
        return matcher(instId).actions(subject, domain, object);
    }

    public List<PolicyRule> rules(String instId, String ptype) {
        return List.copyOf(snapshot(instId).of(requirePtype(ptype)));
    }

    public PolicyRule addRule(String instId, PolicyDefinition definition, String createdBy) {
        validateDefinition(definition);
        PolicyRule rule = policyRepository.insert(instId, definition, createdBy);
        invalidate(instId);
        return rule;
    }

    public void deleteRule(String instId, String id) {
        if (!policyRepository.delete(instId, id)) {
            throw new NotFoundException("POLICY_RULE_NOT_FOUND",
                    "Policy rule was not found: " + id);
        }
        invalidate(instId);
    }

    public void invalidate(String instId) {
        snapshotCache.invalidate(instId);
        modelCache.invalidate(instId);
    }

    private PolicyModelDefinition modelDefinition(String instId) {
        return modelCache.get(instId, this::loadModelDefinition).orElse(null);
    }

    private Optional<PolicyModelDefinition> loadModelDefinition(String instId) {
        PolicyModel model = policyModelRepository.findEnabledDefault(instId);
        if (model == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(PolicyModelValidator.validate(model.modelText()));
        } catch (ValidationException exception) {
            throw new ValidationException(exception.getCode(),
                    "Default policy model " + model.id() + " is invalid: "
                            + exception.getMessage(), exception);
        }
    }

    private PolicyMatcher matcher(String instId) {
        PolicySnapshot snapshot = snapshot(instId);
        return new PolicyMatcher(snapshot.permissions(), snapshot.memberships(),
                new ConditionEvaluator(editionConfig.isEnterprise()));
    }

    private PolicySnapshot snapshot(String instId) {
        return snapshotCache.get(instId, key -> new PolicySnapshot(
                List.copyOf(policyRepository.findByPtype(key, PolicyRule.TYPE_PERMISSION)),
                List.copyOf(policyRepository.findByPtype(key, PolicyRule.TYPE_GROUPING))));
    }

    private boolean hasConsoleRole(String instId, String userId, String role, String scopeId) {
        return snapshot(instId).memberships().stream().anyMatch(rule ->
                userId.equals(rule.v0())
                        && role.equalsIgnoreCase(rule.v1())
                        && scopeId.equals(rule.v2()));
    }

    private Set<String> consoleScopes(String instId, String userId, String role) {
        Set<String> scopes = new LinkedHashSet<>();
        for (PolicyRule rule : snapshot(instId).memberships()) {
            if (userId.equals(rule.v0()) && role.equalsIgnoreCase(rule.v1())
                    && rule.v2() != null && !rule.v2().isBlank()) {
                scopes.add(rule.v2());
            }
        }
        return scopes;
    }

    // Management writes validate here so rule invariants and edition gating stay in one place.
    public void validateDefinition(PolicyDefinition definition) {
        String ptype = requirePtype(definition.ptype());
        requireText("v0", definition.v0());
        requireText("v1", definition.v1());
        requireText("v2", definition.v2());
        if (definition.conditionExpr() != null && !definition.conditionExpr().isBlank()) {
            editionConfig.requireEnterprise("Policy conditions");
        }
        if (PolicyRule.TYPE_PERMISSION.equals(ptype)) {
            requireText("v3", definition.v3());
            String effect = definition.v4() == null
                    ? null : definition.v4().trim().toLowerCase(Locale.ROOT);
            if (effect != null && !effect.isEmpty()
                    && !PolicyRule.EFFECT_ALLOW.equals(effect)
                    && !PolicyRule.EFFECT_DENY.equals(effect)) {
                throw new ValidationException("POLICY_EFFECT_INVALID",
                        "Policy effect must be allow or deny: " + definition.v4());
            }
        }
    }

    private String requirePtype(String ptype) {
        if (PolicyRule.TYPE_PERMISSION.equals(ptype) || PolicyRule.TYPE_GROUPING.equals(ptype)) {
            return ptype;
        }
        throw new ValidationException("POLICY_TYPE_INVALID",
                "Policy type must be p or g: " + ptype);
    }

    private void requireText(String field, String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("POLICY_RULE_INPUT_REQUIRED",
                    "Policy rule " + field + " is required");
        }
    }

    public record PolicySnapshot(List<PolicyRule> permissions, List<PolicyRule> memberships) {

        List<PolicyRule> of(String ptype) {
            return PolicyRule.TYPE_PERMISSION.equals(ptype) ? permissions : memberships;
        }
    }
}
