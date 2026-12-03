package cn.tolim.brainid.communal.data.authz.decision.impl;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessResult;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessService;
import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSnapshot;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersion;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.DataDecision;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DataObligation;
import cn.tolim.brainid.communal.data.authz.decision.DataPolicyEvaluator;
import cn.tolim.brainid.communal.data.authz.decision.DataRequest;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionItem;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.authz.decision.DecisionRequest;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.authz.decision.EffectiveGrant;
import cn.tolim.brainid.communal.data.authz.decision.EffectiveGrantQuery;
import cn.tolim.brainid.communal.data.authz.decision.GrantSource;
import cn.tolim.brainid.communal.data.authz.decision.ResourceAttribute;
import cn.tolim.brainid.communal.data.authz.decision.SourceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthorizationDecisionServiceImplTest {

    private static final String INST_ID = "inst-1";
    private static final String APP_ID = "app-1";
    private static final String USER_ID = "u-1";
    private static final String CODE = "api:order:read";
    private static final AuthorizationVersion VERSION = new AuthorizationVersion(12, 3);

    private ApplicationAccessService applicationAccessService;
    private EffectiveGrantQuery effectiveGrantQuery;
    private DataPolicyEvaluator dataPolicyEvaluator;
    private AuthorizationVersionService versionService;
    private JdbcTemplate jdbcTemplate;
    private AuthorizationDecisionServiceImpl service;

    private AuthorizationApplication application;
    private DecisionContext context;
    private GrantSource roleSource;
    private GrantSource groupSource;

    @BeforeEach
    void setUp() {
        applicationAccessService = mock(ApplicationAccessService.class);
        effectiveGrantQuery = mock(EffectiveGrantQuery.class);
        dataPolicyEvaluator = mock(DataPolicyEvaluator.class);
        versionService = mock(AuthorizationVersionService.class);
        jdbcTemplate = mock(JdbcTemplate.class);
        service = new AuthorizationDecisionServiceImpl(
                applicationAccessService,
                effectiveGrantQuery,
                dataPolicyEvaluator,
                versionService,
                jdbcTemplate,
                50,
                32,
                Duration.ofMinutes(5));
        application = new AuthorizationApplication(
                APP_ID, "My App", INST_ID, AccessMode.RESTRICTED, DataDefault.ALL, 1);
        context = new DecisionContext(
                APP_ID, INST_ID, USER_ID, "zhangsan", "张三", "d-1", "s-1", false, true);
        roleSource = new GrantSource(SourceType.ROLE, "r-1", "ORDER_READER", "Reader");
        groupSource = new GrantSource(SourceType.GROUP, "g-1", "ORDER_GROUP", "Orders");
        allowAccess();
        when(versionService.read(INST_ID, APP_ID)).thenReturn(VERSION);
    }

    @Test
    void allowsGrantedPermissionAndReturnsProvenance() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ALL, true, item(CODE, null)));

        assertThat(result.allowed()).isTrue();
        assertThat(result.version().tenant()).isEqualTo(12);
        assertThat(result.version().app()).isEqualTo(3);
        assertThat(result.results()).singleElement().satisfies(item -> {
            assertThat(item.allowed()).isTrue();
            assertThat(item.reasons()).isEmpty();
            assertThat(item.sources()).containsExactly(roleSource);
            assertThat(item.data()).isNull();
        });
        verify(effectiveGrantQuery)
                .findEffectiveGrants(INST_ID, APP_ID, USER_ID);
    }

    @Test
    void deniesUnknownCodeWithoutEvaluatingData() {
        stubGrants();

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ALL, true, item(CODE, data())));

        assertThat(result.allowed()).isFalse();
        assertThat(result.results()).singleElement().satisfies(item -> {
            assertThat(item.allowed()).isFalse();
            assertThat(item.reasons()).containsExactly(DecisionReason.NOT_GRANTED);
            assertThat(item.sources()).isEmpty();
            assertThat(item.data()).isNull();
        });
        verifyNoInteractions(dataPolicyEvaluator);
    }

    @Test
    void allModeRequiresEveryItem() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));

        DecisionResult result = service.decide(
                context,
                request(
                        DecisionMode.ALL,
                        true,
                        item(CODE, null),
                        item("api:order:refund", null)));

        assertThat(result.allowed()).isFalse();
        assertThat(result.results()).extracting(item -> item.allowed())
                .containsExactly(true, false);
    }

    @Test
    void anyModeAllowsWhenOneItemIsGranted() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));

        DecisionResult result = service.decide(
                context,
                request(
                        DecisionMode.ANY,
                        true,
                        item("api:order:refund", null),
                        item(CODE, null)));

        assertThat(result.allowed()).isTrue();
        assertThat(result.results()).extracting(item -> item.allowed())
                .containsExactly(false, true);
    }

    @Test
    void hidesProvenanceWhenNotRequested() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ALL, false, item(CODE, null)));

        assertThat(result.results()).singleElement()
                .satisfies(item -> assertThat(item.sources()).isEmpty());
    }

    @Test
    void administratorStillRequiresFunctionGrant() {
        context = new DecisionContext(
                APP_ID, INST_ID, USER_ID, "admin", "Admin", "d-1", "s-1", true, true);
        when(applicationAccessService.check(INST_ID, APP_ID, USER_ID, true))
                .thenReturn(new ApplicationAccessResult(true, null, application));
        stubGrants();

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ALL, true, item(CODE, null)));

        assertThat(result.allowed()).isFalse();
        assertThat(result.results().getFirst().reasons())
                .containsExactly(DecisionReason.NOT_GRANTED);
        verify(applicationAccessService)
                .check(INST_ID, APP_ID, USER_ID, true);
    }

    @Test
    void deniedApplicationAccessRejectsAllItems() {
        when(applicationAccessService.check(INST_ID, APP_ID, USER_ID, false))
                .thenReturn(new ApplicationAccessResult(
                        false, DecisionReason.APP_ACCESS_DENIED, application));

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ANY, true, item(CODE, null)));

        assertThat(result.allowed()).isFalse();
        assertThat(result.results()).singleElement().satisfies(item -> {
            assertThat(item.allowed()).isFalse();
            assertThat(item.reasons())
                    .containsExactly(DecisionReason.APP_ACCESS_DENIED);
            assertThat(item.data()).isNull();
        });
        verifyNoInteractions(effectiveGrantQuery, dataPolicyEvaluator);
    }

    @Test
    void disabledApplicationIsReportedBeforeGrantLookup() {
        when(applicationAccessService.check(INST_ID, APP_ID, USER_ID, false))
                .thenReturn(new ApplicationAccessResult(
                        false, DecisionReason.APP_DISABLED, application));

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ALL, true, item(CODE, null)));

        assertThat(result.results().getFirst().reasons())
                .containsExactly(DecisionReason.APP_DISABLED);
        verifyNoInteractions(effectiveGrantQuery, dataPolicyEvaluator);
    }

    @Test
    void disabledSubjectIsRejectedEvenWhenAccessAllows() {
        context = new DecisionContext(
                APP_ID, INST_ID, USER_ID, "zhangsan", "张三", "d-1", "s-1", false, false);

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ALL, true, item(CODE, null)));

        assertThat(result.results().getFirst().reasons())
                .containsExactly(DecisionReason.SUBJECT_DISABLED);
        verifyNoInteractions(effectiveGrantQuery, dataPolicyEvaluator);
    }

    @Test
    void dataDenyOverridesFunctionAllow() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));
        when(dataPolicyEvaluator.evaluate(eq(context), eq(application), any()))
                .thenReturn(new DataDecision(
                        false, DecisionReason.DATA_POLICY_DENIED, null));

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ALL, true, item(CODE, data())));

        assertThat(result.results()).singleElement().satisfies(item -> {
            assertThat(item.allowed()).isFalse();
            assertThat(item.reasons())
                    .containsExactly(DecisionReason.DATA_POLICY_DENIED);
            assertThat(item.data()).isNull();
        });
    }

    @Test
    void returnsDataObligationOnlyForGrantedFunction() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));
        DataObligation obligation = new DataObligation(
                "order", DataScope.SELF, null, List.of());
        when(dataPolicyEvaluator.evaluate(eq(context), eq(application), any()))
                .thenReturn(new DataDecision(true, null, obligation));

        DecisionResult result = service.decide(
                context,
                request(DecisionMode.ALL, true, item(CODE, data())));

        assertThat(result.results()).singleElement().satisfies(item -> {
            assertThat(item.allowed()).isTrue();
            assertThat(item.data()).isEqualTo(obligation);
        });
    }

    @Test
    void cachesGrantsForTheSameVersionAndRefreshesOnVersionChange() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));
        when(versionService.read(INST_ID, APP_ID))
                .thenReturn(new AuthorizationVersion(12, 3))
                .thenReturn(new AuthorizationVersion(13, 3));

        service.decide(context, request(DecisionMode.ALL, true, item(CODE, null)));
        service.decide(context, request(DecisionMode.ALL, true, item(CODE, null)));

        verify(effectiveGrantQuery, times(2))
                .findEffectiveGrants(INST_ID, APP_ID, USER_ID);
    }

    @Test
    void cachesGrantsForTheSameVersion() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));

        service.decide(context, request(DecisionMode.ALL, true, item(CODE, null)));
        service.decide(context, request(DecisionMode.ALL, true, item(CODE, null)));

        verify(effectiveGrantQuery, times(1))
                .findEffectiveGrants(INST_ID, APP_ID, USER_ID);
    }

    @Test
    void cachesAllowedDataDecisionForTheSameVersion() {
        stubGrants(new EffectiveGrant(CODE, "Order read", "api", roleSource));
        when(dataPolicyEvaluator.evaluate(eq(context), eq(application), any()))
                .thenReturn(new DataDecision(
                        true, null, new DataObligation(
                                "order", DataScope.SELF, null, List.of())));

        service.decide(context, request(DecisionMode.ALL, true, item(CODE, data())));
        service.decide(context, request(DecisionMode.ALL, true, item(CODE, data())));

        verify(dataPolicyEvaluator, times(1))
                .evaluate(eq(context), eq(application), any());
    }

    @Test
    void rejectsDuplicateAndOversizedBatches() {
        assertInvalid(request(DecisionMode.ALL, true,
                item(CODE, null), item(CODE, null)));

        List<DecisionItem> tooMany = new ArrayList<>();
        for (int index = 0; index < 51; index++) {
            tooMany.add(item("api:order:item" + index, null));
        }
        assertInvalid(new DecisionRequest(tooMany, DecisionMode.ALL, true));
    }

    @Test
    void rejectsTooManyAttributesAndInvalidCodes() {
        List<ResourceAttribute> attributes = new ArrayList<>();
        for (int index = 0; index < 33; index++) {
            attributes.add(new ResourceAttribute(
                    "resource.field" + index, AttributeValue.of("value")));
        }
        DataRequest tooManyAttributes = new DataRequest(
                "order", "read", attributes);
        assertInvalid(request(
                DecisionMode.ALL, true, item(CODE, tooManyAttributes)));
        assertInvalid(request(
                DecisionMode.ALL, true, item(CODE, new DataRequest(
                        "order", "read",
                        List.of(new ResourceAttribute(
                                "classification", AttributeValue.of("internal")))))));

        assertInvalid(request(
                DecisionMode.ALL, true, item("api:order:*", null)));
    }

    @Test
    void snapshotReturnsPermissionsSourcesAndDatasets() {
        when(effectiveGrantQuery.findEffectiveGrants(INST_ID, APP_ID, USER_ID))
                .thenReturn(List.of(
                        new EffectiveGrant(CODE, "Order read", "api", roleSource),
                        new EffectiveGrant("feature:order:export", "Export", "feature",
                                groupSource)));
        when(jdbcTemplate.queryForList(anyString(), eq(INST_ID), eq(APP_ID)))
                .thenReturn(List.of(Map.of("dataset", "order", "policy_count", 2)));

        AuthorizationSnapshot snapshot = service.snapshot(context);

        assertThat(snapshot.permissions())
                .containsExactly(CODE, "feature:order:export");
        assertThat(snapshot.roles()).containsExactly(roleSource);
        assertThat(snapshot.groups()).containsExactly(groupSource);
        assertThat(snapshot.datasets()).singleElement().satisfies(dataset -> {
            assertThat(dataset.dataset()).isEqualTo("order");
            assertThat(dataset.defaultScope()).isEqualTo(DataDefault.ALL);
            assertThat(dataset.policyCount()).isEqualTo(2);
        });
        assertThat(snapshot.version().tenant()).isEqualTo(12);
        assertThat(snapshot.truncated()).isFalse();
    }

    @Test
    void snapshotRejectsDeniedApplicationAccess() {
        when(applicationAccessService.check(INST_ID, APP_ID, USER_ID, false))
                .thenReturn(new ApplicationAccessResult(
                        false, DecisionReason.APP_ACCESS_DENIED, application));

        assertThatThrownBy(() -> service.snapshot(context))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("APP_ACCESS_DENIED");
        verifyNoInteractions(effectiveGrantQuery);
    }

    @Test
    void propagatesVersionFailure() {
        when(versionService.read(INST_ID, APP_ID))
                .thenThrow(new IllegalStateException("version store unavailable"));

        assertThatThrownBy(() -> service.decide(
                context, request(DecisionMode.ALL, true, item(CODE, null))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("version store unavailable");
    }

    @Test
    void rejectsBlankContextIdentifiers() {
        DecisionContext invalid = new DecisionContext(
                " ", INST_ID, USER_ID, "user", null, null, null, false, true);

        assertThatThrownBy(() -> service.decide(
                invalid, request(DecisionMode.ALL, true, item(CODE, null))))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("appId");
    }

    private void allowAccess() {
        when(applicationAccessService.check(INST_ID, APP_ID, USER_ID, false))
                .thenReturn(new ApplicationAccessResult(true, null, application));
    }

    private void stubGrants(EffectiveGrant... grants) {
        when(effectiveGrantQuery.findEffectiveGrants(INST_ID, APP_ID, USER_ID))
                .thenReturn(List.of(grants));
    }

    private void assertInvalid(DecisionRequest request) {
        assertThatThrownBy(() -> service.decide(context, request))
                .isInstanceOfSatisfying(
                        ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("AUTHORIZATION_INPUT_INVALID"));
        verify(applicationAccessService, never())
                .check(anyString(), anyString(), anyString(), anyBoolean());
    }

    private DecisionRequest request(
            DecisionMode mode, boolean includeProvenance, DecisionItem... items) {
        return new DecisionRequest(List.of(items), mode, includeProvenance);
    }

    private DecisionItem item(String code, DataRequest data) {
        return new DecisionItem(code, data);
    }

    private DataRequest data() {
        return new DataRequest(
                "order",
                "read",
                List.of(new ResourceAttribute(
                        "resource.classification", AttributeValue.of("internal"))));
    }
}
