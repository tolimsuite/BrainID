package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.data.DataPolicy;
import cn.tolim.brainid.communal.data.authz.data.DataPolicyMapper;
import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMaskStrategy;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataPolicyApplicationServiceTest {

    private DataPolicyMapper mapper;
    private AppsService appsService;
    private UserInfoService userInfoService;
    private AuthorizationVersionService versionService;
    private DataPolicyApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        mapper = mock(DataPolicyMapper.class);
        appsService = mock(AppsService.class);
        userInfoService = mock(UserInfoService.class);
        versionService = mock(AuthorizationVersionService.class);
        service = new DataPolicyApplicationService(
                mapper,
                appsService,
                userInfoService,
                mock(GroupsService.class),
                mock(RolesService.class),
                versionService,
                mock(HistorySystemLogsService.class),
                JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build());
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        currentUser.setUsername("admin");
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(application);
        UserInfo subject = new UserInfo();
        subject.setId("u-1");
        subject.setInstId("inst-1");
        when(userInfoService.get("u-1", "inst-1")).thenReturn(subject);
        when(mapper.insert(any(DataPolicy.class))).thenAnswer(invocation -> {
            DataPolicy policy = invocation.getArgument(0);
            policy.setId("dp-1");
            return 1;
        });
    }

    @Test
    void createPersistsJsonScopeAndBumpsApplicationVersion() {
        DataPolicyCreateRequest request = new DataPolicyCreateRequest(
                "app-1", "orders", "read",
                DataPolicySubjectType.USER, "u-1", DataPolicyEffect.ALLOW, 10,
                List.of(new DataPolicyCondition(
                        DataPolicyConditionSource.SUBJECT,
                        "userId",
                        FilterOperator.EQ,
                        List.of(AttributeValue.of("u-1")))),
                DataScope.CUSTOM,
                RowFilterNode.condition("owner_id", FilterOperator.EQ,
                        List.of(AttributeValue.of("u-1"))),
                List.of(new ColumnMask("phone", ColumnMaskStrategy.PARTIAL,
                        3, 4, "*")),
                1);

        DataPolicyView view = service.create(request, currentUser);

        ArgumentCaptor<DataPolicy> captor = ArgumentCaptor.forClass(DataPolicy.class);
        verify(mapper).insert(captor.capture());
        DataPolicy saved = captor.getValue();
        assertThat(saved.getInstId()).isEqualTo("inst-1");
        assertThat(saved.getScope()).isEqualTo("CUSTOM");
        assertThat(saved.getConditionJson()).contains("\"field\":\"userId\"");
        assertThat(saved.getRowFilterJson()).contains("\"field\":\"owner_id\"");
        assertThat(saved.getColumnMasksJson()).contains("\"strategy\":\"PARTIAL\"");
        assertThat(view.id()).isEqualTo("dp-1");
        verify(versionService).bumpApp("inst-1", "app-1");
    }

    @Test
    void noneScopeWithRowFilterIsRejectedBeforePersistence() {
        DataPolicyCreateRequest request = new DataPolicyCreateRequest(
                "app-1", "orders", "read",
                DataPolicySubjectType.USER, "u-1", DataPolicyEffect.ALLOW, 10,
                List.of(), DataScope.NONE,
                RowFilterNode.condition("owner_id", FilterOperator.EQ,
                        List.of(AttributeValue.of("u-1"))),
                List.of(), 1);

        assertThatThrownBy(() -> service.create(request, currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("rowFilter");
        verify(mapper, never()).insert(any(DataPolicy.class));
        verify(versionService, never()).bumpApp(any(), any());
    }

    @Test
    void customScopeRequiresRowFilter() {
        DataPolicyValidateRequest request = new DataPolicyValidateRequest(
                "app-1", "orders", "read",
                DataPolicySubjectType.USER, "u-1", DataPolicyEffect.ALLOW, 10,
                List.of(), DataScope.CUSTOM, null, List.of(), 1);

        DataPolicyValidateResponse response = service.validate(request, currentUser);

        assertThat(response.valid()).isFalse();
        assertThat(response.errors())
                .extracting(DataPolicyValidationError::field)
                .contains("rowFilter");
    }

    @Test
    void allSubjectMustUseWildcardId() {
        DataPolicyCreateRequest request = new DataPolicyCreateRequest(
                "app-1", "orders", "read",
                DataPolicySubjectType.ALL, "u-1", DataPolicyEffect.ALLOW, 10,
                List.of(), DataScope.ALL, null, List.of(), 1);

        assertThatThrownBy(() -> service.create(request, currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("subjectId");
    }

    @Test
    void failedCreateDoesNotBumpVersion() {
        when(mapper.insert(any(DataPolicy.class))).thenReturn(0);
        DataPolicyCreateRequest request = new DataPolicyCreateRequest(
                "app-1", "orders", "read",
                DataPolicySubjectType.USER, "u-1", DataPolicyEffect.ALLOW, 10,
                List.of(), DataScope.ALL, null, List.of(), 1);

        assertThatThrownBy(() -> service.create(request, currentUser))
                .isInstanceOf(ConflictException.class);
        verify(versionService, never()).bumpApp(any(), any());
    }

    @Test
    void fetchUsesTotalRowsForRecordsAndPagesForTotalFields() {
        DataPolicy policy = new DataPolicy();
        policy.setId("dp-1");
        policy.setInstId("inst-1");
        policy.setAppId("app-1");
        policy.setDataset("orders");
        policy.setAction("read");
        policy.setSubjectType("USER");
        policy.setSubjectId("u-1");
        policy.setEffect("ALLOW");
        policy.setPriority(10);
        policy.setScope("ALL");
        policy.setStatus(1);
        when(mapper.findByApp("inst-1", "app-1", null, 1, 10, 10))
                .thenReturn(List.of(policy));
        when(mapper.countByApp("inst-1", "app-1", null, 1)).thenReturn(21L);

        DataPolicyPageResponse response = service.fetch(
                new DataPolicyFetchQuery("app-1", null, 2, 10), currentUser);

        assertThat(response.page()).isEqualTo(2);
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.records()).isEqualTo(21);
        assertThat(response.total()).isEqualTo(3);
        assertThat(response.totalPage()).isEqualTo(3);
        assertThat(response.rows()).hasSize(1);
    }
}
