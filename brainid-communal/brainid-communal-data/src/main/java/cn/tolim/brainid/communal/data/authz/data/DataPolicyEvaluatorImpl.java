package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMaskStrategy;
import cn.tolim.brainid.communal.data.authz.decision.DataDecision;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DataObligation;
import cn.tolim.brainid.communal.data.authz.decision.DataPolicyEvaluator;
import cn.tolim.brainid.communal.data.authz.decision.DataRequest;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DataPolicyEvaluatorImpl implements DataPolicyEvaluator {

    private static final int MAX_ATTRIBUTES = 32;
    private static final int MAX_DEPT_TREE = 2000;
    private static final String OWNER_FIELD = "owner_id";
    private static final String DEPARTMENT_FIELD = "department_id";

    private final DataPolicyMapper dataPolicyMapper;
    private final DataPolicyJsonCodec codec;
    private final DataPolicySubjectResolver subjectResolver;

    public DataPolicyEvaluatorImpl(
            DataPolicyMapper dataPolicyMapper,
            DataPolicyJsonCodec codec,
            DataPolicySubjectResolver subjectResolver) {
        this.dataPolicyMapper = dataPolicyMapper;
        this.codec = codec;
        this.subjectResolver = subjectResolver;
    }

    @Override
    public DataDecision evaluate(
            DecisionContext context,
            AuthorizationApplication application,
            DataRequest request) {
        requireConsistentApplication(context, application);
        if (request.attributes().size() > MAX_ATTRIBUTES) {
            throw new IllegalArgumentException(
                    "attributes must not contain more than " + MAX_ATTRIBUTES + " entries");
        }

        List<DataPolicy> policies = dataPolicyMapper.findActiveByAppAndDataset(
                context.instId(), context.appId(), request.dataset());
        MembershipCache memberships = new MembershipCache();
        List<ResolvedAllow> allows = new ArrayList<>();
        List<DataDecision> denials = new ArrayList<>();
        boolean sawAllowNone = false;
        boolean sawMatchedAllow = false;

        for (DataPolicy policy : policies) {
            if (!actionMatches(policy, request.action())) {
                continue;
            }
            if (!subjectMatches(policy, context, memberships)) {
                continue;
            }
            List<PolicyCondition> conditions = codec.readConditions(policy.getConditionJson());
            if (!DataPolicyConditionMatcher.matches(conditions, context, request)) {
                continue;
            }
            String effect = requireText(policy.getEffect(), "effect", policy);
            if ("DENY".equals(effect)) {
                denials.add(new DataDecision(
                        false, DecisionReason.DATA_POLICY_DENIED, null));
                continue;
            }
            if (!"ALLOW".equals(effect)) {
                throw new IllegalStateException(
                        "Unsupported data policy effect '" + effect
                                + "' for policy " + policy.getId());
            }
            sawMatchedAllow = true;
            DataScope scope = parseScope(policy);
            if (scope == DataScope.NONE) {
                sawAllowNone = true;
                continue;
            }
            ResolvedAllow allow = resolveAllow(policy, scope, context);
            if (allow != null) {
                allows.add(allow);
            }
        }

        if (!denials.isEmpty()) {
            return denials.getFirst();
        }
        if (allows.isEmpty()) {
            if (sawAllowNone || sawMatchedAllow) {
                return denied(DecisionReason.DATA_SCOPE_NOT_GRANTED);
            }
            if (application.dataDefault() == DataDefault.ALL) {
                return new DataDecision(true, null, null);
            }
            return denied(DecisionReason.DATA_SCOPE_NOT_GRANTED);
        }

        RowFilterNode rowFilter = mergeRowFilters(allows);
        DataScope scope = rowFilter == null
                ? DataScope.ALL
                : broadestScope(allows);
        List<ColumnMask> masks = mergeColumnMasks(allows);
        DataObligation obligation = new DataObligation(
                request.dataset(), scope, rowFilter, masks);
        return new DataDecision(true, null, obligation);
    }

    private void requireConsistentApplication(
            DecisionContext context,
            AuthorizationApplication application) {
        if (!context.appId().equals(application.appId())) {
            throw new IllegalArgumentException(
                    "Application does not match decision context: "
                            + application.appId() + " != " + context.appId());
        }
        if (!context.instId().equals(application.instId())) {
            throw new IllegalArgumentException(
                    "Application tenant does not match decision context: "
                            + application.instId() + " != " + context.instId());
        }
    }

    private boolean actionMatches(DataPolicy policy, String action) {
        String policyAction = policy.getAction();
        return policyAction == null
                || policyAction.isBlank()
                || "*".equals(policyAction)
                || policyAction.equals(action);
    }

    private boolean subjectMatches(
            DataPolicy policy,
            DecisionContext context,
            MembershipCache memberships) {
        String subjectType = requireText(
                policy.getSubjectType(), "subjectType", policy);
        String subjectId = requireText(
                policy.getSubjectId(), "subjectId", policy);
        return switch (subjectType) {
            case "ALL" -> true;
            case "USER" -> subjectId.equals(context.userId());
            case "ROLE" -> memberships.roles(context, subjectResolver).contains(subjectId);
            case "GROUP" -> memberships.groups(context, subjectResolver).contains(subjectId);
            default -> throw new IllegalStateException(
                    "Unsupported data policy subject type '" + subjectType
                            + "' for policy " + policy.getId());
        };
    }

    private ResolvedAllow resolveAllow(
            DataPolicy policy,
            DataScope scope,
            DecisionContext context) {
        RowFilterNode preset = presetFilter(scope, context, policy);
        if (preset == null && scope != DataScope.ALL && scope != DataScope.CUSTOM) {
            return null;
        }
        RowFilterNode policyFilter = codec.readRowFilter(policy.getRowFilterJson());
        if (scope == DataScope.CUSTOM && policyFilter == null) {
            throw new IllegalStateException(
                    "CUSTOM data policy requires a row filter: " + policy.getId());
        }
        requireValidRowFilter(policyFilter, policy.getId());
        RowFilterNode combined = combineAnd(preset, policyFilter);
        List<ColumnMask> masks = codec.readColumnMasks(policy.getColumnMasksJson())
                .stream()
                .map(mask -> requireValidMask(mask, policy.getId()))
                .toList();
        return new ResolvedAllow(scope, combined, masks);
    }

    private void requireValidRowFilter(RowFilterNode node, String policyId) {
        if (node == null) {
            return;
        }
        if (node.all() != null) {
            node.all().forEach(child -> requireValidRowFilter(child, policyId));
            return;
        }
        if (node.any() != null) {
            node.any().forEach(child -> requireValidRowFilter(child, policyId));
            return;
        }
        if (node.values() == null || node.values().isEmpty()) {
            throw new IllegalStateException(
                    "Data policy " + policyId + " has an empty row filter value list");
        }
        if (node.values().size() > PolicyCondition.MAX_VALUES) {
            throw new IllegalStateException(
                    "Data policy " + policyId + " row filter exceeds "
                            + PolicyCondition.MAX_VALUES + " values");
        }
    }

    private ColumnMask requireValidMask(ColumnMask mask, String policyId) {
        if (mask.column().isBlank()) {
            throw new IllegalStateException(
                    "Data policy " + policyId + " has a blank mask column");
        }
        if (mask.strategy() == ColumnMaskStrategy.MASK
                && (mask.mask() == null || mask.mask().isBlank())) {
            throw new IllegalStateException(
                    "Data policy " + policyId + " MASK column requires a mask value");
        }
        if (mask.strategy() == ColumnMaskStrategy.PARTIAL) {
            requireMaskParam(mask.keepPrefix(), "keepPrefix", mask.column());
            requireMaskParam(mask.keepSuffix(), "keepSuffix", mask.column());
        }
        return mask;
    }

    private RowFilterNode presetFilter(
            DataScope scope,
            DecisionContext context,
            DataPolicy policy) {
        return switch (scope) {
            case ALL, CUSTOM -> null;
            case NONE -> null;
            case SELF -> condition(
                    OWNER_FIELD, context.userId());
            case DEPT -> departmentFilter(context.departmentId());
            case DEPT_TREE -> departmentTreeFilter(context, policy);
        };
    }

    private RowFilterNode departmentFilter(String departmentId) {
        if (departmentId == null || departmentId.isBlank()) {
            return null;
        }
        return condition(DEPARTMENT_FIELD, departmentId);
    }

    private RowFilterNode departmentTreeFilter(
            DecisionContext context,
            DataPolicy policy) {
        String departmentId = context.departmentId();
        if (departmentId == null || departmentId.isBlank()) {
            return null;
        }
        DataPolicySubjectResolver.OrganizationPath organization =
                subjectResolver.findOrganization(context.instId(), departmentId);
        if (organization == null) {
            return null;
        }
        List<String> descendantIds = subjectResolver.findDescendantOrganizationIds(
                context.instId(), organization.codePath(), MAX_DEPT_TREE);
        List<String> departmentIds = new ArrayList<>(descendantIds.size() + 1);
        departmentIds.add(departmentId);
        for (String descendantId : descendantIds) {
            if (!departmentId.equals(descendantId)) {
                departmentIds.add(descendantId);
            }
        }
        return RowFilterNode.condition(
                DEPARTMENT_FIELD,
                FilterOperator.IN,
                departmentIds.stream().map(AttributeValue::of).toList());
    }

    private RowFilterNode condition(String field, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return RowFilterNode.condition(
                field, FilterOperator.EQ, List.of(AttributeValue.of(value)));
    }

    private RowFilterNode combineAnd(RowFilterNode left, RowFilterNode right) {
        if (left == null) {
            return right;
        }
        if (right == null) {
            return left;
        }
        return RowFilterNode.all(List.of(left, right));
    }

    private RowFilterNode mergeRowFilters(List<ResolvedAllow> allows) {
        List<RowFilterNode> filters = new ArrayList<>();
        for (ResolvedAllow allow : allows) {
            if (allow.rowFilter() == null) {
                return null;
            }
            filters.add(allow.rowFilter());
        }
        if (filters.size() == 1) {
            return filters.getFirst();
        }
        return RowFilterNode.any(filters);
    }

    private DataScope broadestScope(List<ResolvedAllow> allows) {
        return allows.stream()
                .map(ResolvedAllow::scope)
                .max(Comparator.comparingInt(this::scopeRank))
                .orElse(DataScope.NONE);
    }

    private int scopeRank(DataScope scope) {
        return switch (scope) {
            case ALL -> 5;
            case DEPT_TREE -> 4;
            case DEPT -> 3;
            case SELF -> 2;
            case CUSTOM -> 1;
            case NONE -> 0;
        };
    }

    private List<ColumnMask> mergeColumnMasks(List<ResolvedAllow> allows) {
        Map<String, ColumnMask> merged = new LinkedHashMap<>();
        for (ResolvedAllow allow : allows) {
            for (ColumnMask mask : allow.columnMasks()) {
                merged.merge(mask.column(), mask, this::strictestMask);
            }
        }
        return merged.values().stream()
                .sorted(Comparator.comparing(ColumnMask::column))
                .toList();
    }

    private ColumnMask strictestMask(ColumnMask left, ColumnMask right) {
        int leftRank = maskRank(left.strategy());
        int rightRank = maskRank(right.strategy());
        if (leftRank != rightRank) {
            return leftRank > rightRank ? left : right;
        }
        if (left.strategy() == ColumnMaskStrategy.PARTIAL) {
            int keepPrefix = Math.min(
                    requireMaskParam(left.keepPrefix(), "keepPrefix", left.column()),
                    requireMaskParam(right.keepPrefix(), "keepPrefix", right.column()));
            int keepSuffix = Math.min(
                    requireMaskParam(left.keepSuffix(), "keepSuffix", left.column()),
                    requireMaskParam(right.keepSuffix(), "keepSuffix", right.column()));
            String mask = left.mask() != null ? left.mask() : right.mask();
            return new ColumnMask(
                    left.column(), ColumnMaskStrategy.PARTIAL,
                    keepPrefix, keepSuffix, mask);
        }
        return left;
    }

    private int requireMaskParam(Integer value, String name, String column) {
        if (value == null || value < 0) {
            throw new IllegalStateException(
                    "PARTIAL mask requires a non-negative " + name
                            + " for column " + column);
        }
        return value;
    }

    private int maskRank(ColumnMaskStrategy strategy) {
        return switch (strategy) {
            case HIDE -> 6;
            case NULL -> 5;
            case MASK -> 4;
            case PARTIAL -> 3;
            case HASH -> 2;
            case NONE -> 1;
        };
    }

    private DataScope parseScope(DataPolicy policy) {
        String scope = requireText(policy.getScope(), "scope", policy);
        try {
            return DataScope.valueOf(scope);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Unsupported data policy scope '" + scope
                            + "' for policy " + policy.getId(), exception);
        }
    }

    private String requireText(String value, String field, DataPolicy policy) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Data policy " + policy.getId() + " has no " + field);
        }
        return value;
    }

    private DataDecision denied(DecisionReason reason) {
        return new DataDecision(false, reason, null);
    }

    private record ResolvedAllow(
            DataScope scope,
            RowFilterNode rowFilter,
            List<ColumnMask> columnMasks) {
    }

    private static final class MembershipCache {

        private Set<String> roles;
        private Set<String> groups;

        Set<String> roles(
                DecisionContext context,
                DataPolicySubjectResolver resolver) {
            if (roles == null) {
                roles = resolver.findActiveRoleIds(
                        context.instId(), context.appId(), context.userId());
            }
            return roles;
        }

        Set<String> groups(
                DecisionContext context,
                DataPolicySubjectResolver resolver) {
            if (groups == null) {
                groups = resolver.findActiveGroupIds(
                        context.instId(), context.userId());
            }
            return groups;
        }
    }
}
