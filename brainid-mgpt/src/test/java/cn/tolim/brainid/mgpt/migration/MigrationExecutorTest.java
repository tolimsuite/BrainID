package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MigrationExecutorTest {

    private static final Instant NOW = Instant.parse("2026-05-01T00:00:00Z");

    private UserInfoService userInfoService;
    private OrganizationsService organizationsService;
    private GroupsService groupsService;
    private MigrationExecutor executor;

    @BeforeEach
    void setUp() {
        userInfoService = mock(UserInfoService.class);
        organizationsService = mock(OrganizationsService.class);
        groupsService = mock(GroupsService.class);
        executor = new MigrationExecutor(userInfoService, organizationsService, groupsService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void dryRunCountsRowsWithoutImporting() {
        when(userInfoService.findByUsernameAndInstId("bob", "inst-1")).thenReturn(new UserInfo());

        MigrationRunSummary summary = executor.execute("inst-1", "admin", mapping(), List.of(
                new MigrationRow(2, Map.of("login", "sara")),
                new MigrationRow(3, Map.of("login", "bob")),
                new MigrationRow(4, Map.of("mail", "missing@example.com"))), true);

        assertThat(summary.total()).isEqualTo(3);
        assertThat(summary.succeeded()).isEqualTo(1);
        assertThat(summary.skipped()).isEqualTo(1);
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.dryRun()).isTrue();
        assertThat(summary.messages()).containsExactly(
                "Row 3: user already exists",
                "Row 4: username is required");
        verify(userInfoService, never()).insert(any(UserInfo.class), anyBoolean());
        verifyNoInteractions(organizationsService);
        verifyNoInteractions(groupsService);
    }

    @Test
    void importsAUserWithItsMappedOrganizationAndGroup() {
        when(userInfoService.randomPassword()).thenReturn("Generated#1");
        when(userInfoService.insert(any(UserInfo.class), eq(true))).thenReturn(true);
        when(organizationsService.insert(any(Organizations.class))).thenReturn(true);
        when(groupsService.insert(any(Groups.class))).thenReturn(true);

        MigrationRunSummary summary = executor.execute("inst-1", "admin", mapping(), List.of(
                new MigrationRow(2, Map.of(
                        "login", "sara",
                        "mail", "sara@example.com",
                        "name", "Sara",
                        "state", "2",
                        "dept", "D1",
                        "dept_name", "Engineering",
                        "group", "G1",
                        "group_name", "Payments"))), false);

        assertThat(summary.succeeded()).isEqualTo(1);
        assertThat(summary.failed()).isZero();
        assertThat(summary.messages()).isEmpty();

        ArgumentCaptor<Organizations> organization = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationsService).insert(organization.capture());
        assertThat(organization.getValue().getOrgCode()).isEqualTo("D1");
        assertThat(organization.getValue().getOrgName()).isEqualTo("Engineering");
        assertThat(organization.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(organization.getValue().getType()).isEqualTo("department");

        ArgumentCaptor<Groups> group = ArgumentCaptor.forClass(Groups.class);
        verify(groupsService).insert(group.capture());
        assertThat(group.getValue().getGroupCode()).isEqualTo("G1");
        assertThat(group.getValue().getGroupName()).isEqualTo("Payments");
        assertThat(group.getValue().getCategory()).isEqualTo(Groups.Category.STATIC);
        assertThat(group.getValue().getCodePath()).isEqualTo("/" + group.getValue().getId() + "/");

        ArgumentCaptor<UserInfo> user = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).insert(user.capture(), eq(true));
        assertThat(user.getValue().getUsername()).isEqualTo("sara");
        assertThat(user.getValue().getEmail()).isEqualTo("sara@example.com");
        assertThat(user.getValue().getDisplayName()).isEqualTo("Sara");
        assertThat(user.getValue().getStatus()).isEqualTo(2);
        assertThat(user.getValue().getOrgId()).isEqualTo(organization.getValue().getId());
        assertThat(user.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(user.getValue().getCreatedBy()).isEqualTo("admin");
        assertThat(user.getValue().getPassword()).isEqualTo("Generated#1");
    }

    @Test
    void reusesAnExistingOrganizationByCode() {
        Organizations existing = new Organizations();
        existing.setId("org-1");
        when(organizationsService.get(any(Query.class))).thenReturn(existing);
        when(userInfoService.insert(any(UserInfo.class), eq(true))).thenReturn(true);

        MigrationRunSummary summary = executor.execute("inst-1", "admin", mapping(), List.of(
                new MigrationRow(2, Map.of("login", "sara", "dept", "D1"))), false);

        assertThat(summary.succeeded()).isEqualTo(1);
        verify(organizationsService, never()).insert(any(Organizations.class));
        ArgumentCaptor<UserInfo> user = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).insert(user.capture(), eq(true));
        assertThat(user.getValue().getOrgId()).isEqualTo("org-1");
    }

    @Test
    void rejectsValuesLongerThanTheStoredColumns() {
        MigrationRunSummary summary = executor.execute("inst-1", "admin",
                MigrationMapping.parse("""
                        {"users": {"username": "login"}}
                        """),
                List.of(new MigrationRow(2, Map.of("login", "u".repeat(101)))), true);

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.messages()).containsExactly(
                "Row 2: username exceeds 100 characters");
        verifyNoInteractions(userInfoService);
    }

    @Test
    void rejectsANonNumericStatus() {
        MigrationRunSummary summary = executor.execute("inst-1", "admin", mapping(), List.of(
                new MigrationRow(2, Map.of("login", "sara", "state", "active"))), true);

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.messages()).containsExactly(
                "Row 2: status must be a number between 1 and 15");
        verifyNoInteractions(userInfoService);
    }

    @Test
    void failsTheRowWhenTheUserCannotBeStored() {
        when(userInfoService.insert(any(UserInfo.class), eq(true))).thenReturn(false);

        MigrationRunSummary summary = executor.execute("inst-1", "admin", mapping(), List.of(
                new MigrationRow(2, Map.of("login", "sara"))), false);

        assertThat(summary.failed()).isEqualTo(1);
        assertThat(summary.messages()).containsExactly("Row 2: user could not be created");
    }

    private static MigrationMapping mapping() {
        return MigrationMapping.parse("""
                {
                  "users": {"username": "login", "email": "mail", "displayName": "name",
                            "status": "state", "orgCode": "dept"},
                  "organizations": {"orgCode": "dept", "orgName": "dept_name",
                                    "parentCode": "parent"},
                  "groups": {"groupCode": "group", "groupName": "group_name"}
                }
                """);
    }
}