package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMaskStrategy;
import cn.tolim.brainid.communal.data.authz.decision.DataDecision;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DataRequest;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.ResourceAttribute;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataPolicyEvaluatorImplTest {

    private static final String INST_ID = "inst-1";
    private static final String APP_ID = "app-1";
    private static final String USER_ID = "u-1";
    private static final String DEPARTMENT_ID = "d-1";
    private static final String DATASET = "order";

    private DataPolicyMapper mapper;
    private DataPolicySubjectResolver resolver;
    private DataPolicyJsonCodec codec;
    private DataPolicyEvaluatorImpl evaluator;

    @BeforeEach
    void setUp() {
        mapper = mock(DataPolicyMapper.class);
        resolver = mock(DataPolicySubjectResolver.class);
        codec = new DataPolicyJsonCodec();
        evaluator = new DataPolicyEvaluatorImpl(mapper, codec, resolver);
    }

    @Test
    void expandsSelfScope() {
        stubPolicies(policy("p-1", "ALLOW", "SELF", "ALL", "*",
                null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.obligation().scope()).isEqualTo(DataScope.SELF);
        assertThat(decision.obligation().rowFilter().field()).isEqualTo("owner_id");
        assertThat(decision.obligation().rowFilter().op()).isEqualTo(FilterOperator.EQ);
        assertThat(decision.obligation().rowFilter().values())
                .extracting(AttributeValue::value)
                .containsExactly(USER_ID);
    }

    @Test
    void expandsDepartmentScope() {
        stubPolicies(policy("p-1", "ALLOW", "DEPT", "ALL", "*",
                null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.obligation().scope()).isEqualTo(DataScope.DEPT);
        assertThat(decision.obligation().rowFilter().field()).isEqualTo("department_id");
        assertThat(decision.obligation().rowFilter().values())
                .extracting(AttributeValue::value)
                .containsExactly(DEPARTMENT_ID);
    }

    @Test
    void expandsDepartmentTreeWithActiveDescendants() {
        when(resolver.findOrganization(INST_ID, DEPARTMENT_ID))
                .thenReturn(new DataPolicySubjectResolver.OrganizationPath(
                        DEPARTMENT_ID, "/1/2/"));
        when(resolver.findDescendantOrganizationIds(INST_ID, "/1/2/", 2000))
                .thenReturn(List.of(DEPARTMENT_ID, "d-2", "d-3"));
        stubPolicies(policy("p-1", "ALLOW", "DEPT_TREE", "ALL", "*",
                null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.obligation().scope()).isEqualTo(DataScope.DEPT_TREE);
        assertThat(decision.obligation().rowFilter().op()).isEqualTo(FilterOperator.IN);
        assertThat(decision.obligation().rowFilter().values())
                .extracting(AttributeValue::value)
                .containsExactly(DEPARTMENT_ID, "d-2", "d-3");
    }

    @Test
    void deniesWhenDepartmentTreeOrganizationIsMissing() {
        stubPolicies(policy("p-1", "ALLOW", "DEPT_TREE", "ALL", "*",
                null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.ALL, request());

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reason()).isEqualTo(DecisionReason.DATA_SCOPE_NOT_GRANTED);
    }

    @Test
    void combinesPolicyFiltersAsOrOfAnd() {
        RowFilterNode selfExtra = RowFilterNode.condition(
                "classification", FilterOperator.EQ, List.of(AttributeValue.of("internal")));
        RowFilterNode custom = RowFilterNode.condition(
                "status", FilterOperator.EQ, List.of(AttributeValue.of("active")));
        stubPolicies(
                policy("p-1", "ALLOW", "SELF", "ALL", "*",
                        selfExtra, List.of(), List.of()),
                policy("p-2", "ALLOW", "CUSTOM", "ALL", "*",
                        custom, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        RowFilterNode rowFilter = decision.obligation().rowFilter();
        assertThat(rowFilter.any()).hasSize(2);
        assertThat(rowFilter.any().getFirst().all()).hasSize(2);
        assertThat(rowFilter.any().getFirst().all().getFirst().field())
                .isEqualTo("owner_id");
        assertThat(rowFilter.any().getFirst().all().getLast().field())
                .isEqualTo("classification");
        assertThat(rowFilter.any().getLast().field()).isEqualTo("status");
    }

    @Test
    void denyOverridesAllow() {
        stubPolicies(
                policy("p-1", "ALLOW", "ALL", "ALL", "*",
                        null, List.of(), List.of()),
                policy("p-2", "DENY", "ALL", "ALL", "*",
                        null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reason()).isEqualTo(DecisionReason.DATA_POLICY_DENIED);
    }

    @Test
    void nonMatchingDenyDoesNotDeny() {
        stubPolicies(
                policy("p-1", "ALLOW", "ALL", "ALL", "*",
                        null, List.of(), List.of()),
                policyWithAction("p-2", "DENY", "ALL", "ALL", "write",
                        null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.allowed()).isTrue();
    }

    @Test
    void mergesColumnMasksByStrictestStrategy() {
        stubPolicies(
                policy("p-1", "ALLOW", "SELF", "ALL", "*", null,
                        List.of(
                                new ColumnMask("phone", ColumnMaskStrategy.PARTIAL, 3, 4, "*"),
                                new ColumnMask("email", ColumnMaskStrategy.MASK, null, null, "***")),
                        List.of()),
                policy("p-2", "ALLOW", "DEPT", "ALL", "*", null,
                        List.of(new ColumnMask("phone", ColumnMaskStrategy.HIDE, null, null, null)),
                        List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.obligation().columnMasks())
                .extracting(ColumnMask::column, ColumnMask::strategy)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("email", ColumnMaskStrategy.MASK),
                        org.assertj.core.groups.Tuple.tuple("phone", ColumnMaskStrategy.HIDE));
    }

    @Test
    void appliesDataDefaultWhenNoPolicyMatches() {
        stubPolicies();

        DataDecision allowed = evaluate(DataDefault.ALL, request());
        DataDecision denied = evaluate(DataDefault.NONE, request());

        assertThat(allowed.allowed()).isTrue();
        assertThat(allowed.obligation()).isNull();
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.reason()).isEqualTo(DecisionReason.DATA_SCOPE_NOT_GRANTED);
    }

    @Test
    void appliesSubjectResourceAndContextConditions() {
        List<PolicyCondition> conditions = List.of(
                new PolicyCondition(
                        PolicyConditionSource.SUBJECT,
                        "departmentId",
                        FilterOperator.EQ,
                        List.of(AttributeValue.of(DEPARTMENT_ID))),
                new PolicyCondition(
                        PolicyConditionSource.RESOURCE,
                        "classification",
                        FilterOperator.EQ,
                        List.of(AttributeValue.of("internal"))),
                new PolicyCondition(
                        PolicyConditionSource.CONTEXT,
                        "action",
                        FilterOperator.EQ,
                        List.of(AttributeValue.of("read"))));
        stubPolicies(policy("p-1", "ALLOW", "SELF", "USER", USER_ID,
                null, List.of(), conditions));
        DataRequest request = new DataRequest(DATASET, "read", List.of(
                new ResourceAttribute("classification", AttributeValue.of("internal"))));

        DataDecision decision = evaluate(DataDefault.NONE, request);

        assertThat(decision.allowed()).isTrue();
    }

    @Test
    void missingAttributeMakesConditionFalse() {
        List<PolicyCondition> conditions = List.of(new PolicyCondition(
                PolicyConditionSource.RESOURCE,
                "classification",
                FilterOperator.EQ,
                List.of(AttributeValue.of("internal"))));
        stubPolicies(policy("p-1", "ALLOW", "ALL", "ALL", "*",
                null, List.of(), conditions));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.allowed()).isFalse();
    }

    @Test
    void unknownSubjectFieldDoesNotMatch() {
        List<PolicyCondition> conditions = List.of(new PolicyCondition(
                PolicyConditionSource.SUBJECT,
                "secret",
                FilterOperator.EQ,
                List.of(AttributeValue.of("x"))));
        stubPolicies(policy("p-1", "ALLOW", "ALL", "ALL", "*",
                null, List.of(), conditions));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.allowed()).isFalse();
    }

    @Test
    void resolvesRoleAndGroupSubjects() {
        when(resolver.findActiveRoleIds(INST_ID, APP_ID, USER_ID))
                .thenReturn(Set.of("role-1"));
        when(resolver.findActiveGroupIds(INST_ID, USER_ID))
                .thenReturn(Set.of("group-1"));
        stubPolicies(
                policy("p-1", "ALLOW", "ALL", "ROLE", "role-1",
                        null, List.of(), List.of()),
                policy("p-2", "ALLOW", "ALL", "GROUP", "group-1",
                        null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.allowed()).isTrue();
        verify(resolver).findActiveRoleIds(INST_ID, APP_ID, USER_ID);
        verify(resolver).findActiveGroupIds(INST_ID, USER_ID);
    }

    @Test
    void inactiveRoleSubjectDoesNotMatch() {
        when(resolver.findActiveRoleIds(INST_ID, APP_ID, USER_ID))
                .thenReturn(Set.of());
        stubPolicies(policy("p-1", "ALLOW", "ALL", "ROLE", "role-1",
                null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.NONE, request());

        assertThat(decision.allowed()).isFalse();
    }

    @Test
    void allowNoneDeniesEvenWhenDataDefaultIsAll() {
        stubPolicies(policy("p-1", "ALLOW", "NONE", "ALL", "*",
                null, List.of(), List.of()));

        DataDecision decision = evaluate(DataDefault.ALL, request());

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reason()).isEqualTo(DecisionReason.DATA_SCOPE_NOT_GRANTED);
    }

    @Test
    void actionWildcardMatchesAndSpecificActionDoesNot() {
        stubPolicies(
                policyWithAction("p-1", "ALLOW", "ALL", "ALL", "write",
                        null, List.of(), List.of()));

        DataDecision denied = evaluate(DataDefault.NONE, request());
        DataDecision allowed = evaluate(
                DataDefault.NONE, new DataRequest(DATASET, "write", List.of()));

        assertThat(denied.allowed()).isFalse();
        assertThat(allowed.allowed()).isTrue();
    }

    @Test
    void rejectsAttributeCountAboveLimit() {
        List<ResourceAttribute> attributes = java.util.stream.IntStream.range(0, 33)
                .mapToObj(index -> new ResourceAttribute(
                        "attr" + index, AttributeValue.of("value")))
                .toList();

        assertThatThrownBy(() -> evaluate(
                DataDefault.NONE, new DataRequest(DATASET, "read", attributes)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32");
    }

    @Test
    void rejectsStoredConditionValuesAboveLimit() {
        StringBuilder values = new StringBuilder();
        for (int index = 0; index < 2001; index++) {
            if (index > 0) {
                values.append(',');
            }
            values.append("{\"type\":\"STRING\",\"value\":\"u-1\"}");
        }
        DataPolicy policy = policy("p-1", "ALLOW", "ALL", "ALL", "*",
                null, List.of(), List.of());
        policy.setConditionJson("""
                [{"source":"SUBJECT","field":"userId","op":"IN","values":[%s]}]
                """.formatted(values));
        stubPolicies(policy);

        assertThatThrownBy(() -> evaluate(DataDefault.NONE, request()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("conditions");
    }

    @Test
    void rejectsStoredRowFilterValuesAboveLimit() {
        StringBuilder values = new StringBuilder();
        for (int index = 0; index < 2001; index++) {
            if (index > 0) {
                values.append(',');
            }
            values.append("{\"type\":\"STRING\",\"value\":\"u-1\"}");
        }
        DataPolicy policy = policy("p-1", "ALLOW", "CUSTOM", "ALL", "*",
                null, List.of(), List.of());
        policy.setRowFilterJson("""
                {"field":"owner_id","op":"IN","values":[%s]}
                """.formatted(values));
        stubPolicies(policy);

        assertThatThrownBy(() -> evaluate(DataDefault.NONE, request()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("2000");
    }

    @Test
    void rejectsInvalidPartialMask() {
        stubPolicies(policy("p-1", "ALLOW", "ALL", "ALL", "*", null,
                List.of(new ColumnMask("phone", ColumnMaskStrategy.PARTIAL, 3, null, "*")),
                List.of()));

        assertThatThrownBy(() -> evaluate(DataDefault.NONE, request()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("keepSuffix");
    }

    @Test
    void rejectsApplicationFromAnotherTenant() {
        AuthorizationApplication otherTenant = new AuthorizationApplication(
                APP_ID, "Orders", "inst-2", AccessMode.OPEN, DataDefault.ALL, 1);

        assertThatThrownBy(() -> evaluator.evaluate(context(), otherTenant, request()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tenant");
    }

    private DataDecision evaluate(DataDefault dataDefault, DataRequest request) {
        AuthorizationApplication application = new AuthorizationApplication(
                APP_ID, "Orders", INST_ID, AccessMode.RESTRICTED, dataDefault, 1);
        return evaluator.evaluate(context(), application, request);
    }

    private DecisionContext context() {
        return new DecisionContext(
                APP_ID,
                INST_ID,
                USER_ID,
                "alice",
                "Alice",
                DEPARTMENT_ID,
                null,
                false,
                true);
    }

    private DataRequest request() {
        return new DataRequest(DATASET, "read", List.of());
    }

    private void stubPolicies(DataPolicy... policies) {
        when(mapper.findActiveByAppAndDataset(INST_ID, APP_ID, DATASET))
                .thenReturn(List.of(policies));
    }

    private DataPolicy policy(
            String id,
            String effect,
            String scope,
            String subjectType,
            String subjectId,
            RowFilterNode rowFilter,
            List<ColumnMask> columnMasks,
            List<PolicyCondition> conditions) {
        DataPolicy policy = new DataPolicy();
        policy.setId(id);
        policy.setInstId(INST_ID);
        policy.setAppId(APP_ID);
        policy.setDataset(DATASET);
        policy.setScope(scope);
        policy.setAction("*");
        policy.setSubjectType(subjectType);
        policy.setSubjectId(subjectId);
        policy.setEffect(effect);
        policy.setPriority(100);
        policy.setStatus(1);
        policy.setConditionJson(codec.writeConditions(conditions));
        policy.setRowFilterJson(codec.writeRowFilter(rowFilter));
        policy.setColumnMasksJson(codec.writeColumnMasks(columnMasks));
        return policy;
    }

    private DataPolicy policyWithAction(
            String id,
            String effect,
            String scope,
            String subjectType,
            String action,
            RowFilterNode rowFilter,
            List<ColumnMask> columnMasks,
            List<PolicyCondition> conditions) {
        DataPolicy policy = policy(
                id, effect, scope, subjectType, "*",
                rowFilter, columnMasks, conditions);
        policy.setAction(action);
        return policy;
    }
}
