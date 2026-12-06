package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.usertag.UserTag;
import cn.tolim.brainid.communal.data.idm.usertag.UserTagStore;
import cn.tolim.brainid.communal.data.idm.userops.UserExportColumn;
import cn.tolim.brainid.communal.data.idm.userops.UserExportCriteria;
import cn.tolim.brainid.communal.data.idm.userops.UserExportRepository;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserExportApplicationServiceTest {

    private UserExportRepository userExportRepository;
    private UserTagStore userTagStore;
    private ConsoleScopeGuard scopeGuard;
    private AuditEventPublisher auditEventPublisher;
    private UserExportApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        userExportRepository = mock(UserExportRepository.class);
        userTagStore = mock(UserTagStore.class);
        scopeGuard = mock(ConsoleScopeGuard.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new UserExportApplicationService(userExportRepository, userTagStore,
                scopeGuard, auditEventPublisher);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(true);
    }

    @Test
    void exportWritesHeaderAndEscapedRows() throws Exception {
        doAnswer(invocation -> {
            Consumer<String[]> rowConsumer = invocation.getArgument(2);
            rowConsumer.accept(new String[]{"u1", "alice", "Alice, A."});
            rowConsumer.accept(new String[]{"u2", "bob", "Bob \"the builder\""});
            return null;
        }).when(userExportRepository).stream(any(), anyList(), any());
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        service.export(new UserExportQuery(null, null, null, null, null, null,
                null, null, null, null, null, "id,username,displayName"), currentUser, output);

        String csv = output.toString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("id,username,displayName\r\n");
        assertThat(csv).contains("u1,alice,\"Alice, A.\"\r\n");
        assertThat(csv).contains("u2,bob,\"Bob \"\"the builder\"\"\"\r\n");
        @SuppressWarnings("rawtypes")
        ArgumentCaptor<Map> payload = ArgumentCaptor.forClass(Map.class);
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("admin-1"),
                eq("admin"), eq("USER_EXPORTED"), eq("user_export"), eq("admin-1"),
                payload.capture());
        assertThat(payload.getValue()).containsEntry("records", 2L).containsEntry("fields", 3);
    }

    @Test
    void exportDefaultsToTenantWideColumns() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        service.export(new UserExportQuery(null, null, null, null, null, null,
                null, null, null, null, null, null), currentUser, output);

        String csv = output.toString(StandardCharsets.UTF_8);
        assertThat(csv).startsWith("id,username,displayName,email,mobile,employeeNumber,"
                + "userType,status\r\n");
        ArgumentCaptor<UserExportCriteria> criteria =
                ArgumentCaptor.forClass(UserExportCriteria.class);
        verify(userExportRepository).stream(criteria.capture(), anyList(), any());
        assertThat(criteria.getValue().instId()).isEqualTo("inst-1");
        assertThat(criteria.getValue().orgIds()).isNull();
    }

    @Test
    void exportRejectsUnknownField() {
        assertThatThrownBy(() -> service.export(new UserExportQuery(null, null, null,
                null, null, null, null, null, null, null, null, "id,password"),
                currentUser, new ByteArrayOutputStream()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Unknown export field");
    }

    @Test
    void orgAdminWithoutScopesExportsOnlyTheHeader() throws Exception {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of());
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        service.export(new UserExportQuery(null, null, null, null, null, null,
                null, null, null, null, null, "id,username"), currentUser, output);

        assertThat(output.toString(StandardCharsets.UTF_8)).isEqualTo("id,username\r\n");
        verify(userExportRepository, never()).stream(any(), anyList(), any());
    }

    @Test
    void orgAdminScopesAreRestrictedToTheRequestedOrganization() throws Exception {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of("org-1", "org-2"));

        service.export(new UserExportQuery(null, null, null, null, null, null,
                null, null, "org-1", null, null, "id"), currentUser,
                new ByteArrayOutputStream());

        ArgumentCaptor<UserExportCriteria> criteria =
                ArgumentCaptor.forClass(UserExportCriteria.class);
        verify(userExportRepository).stream(criteria.capture(), anyList(), any());
        assertThat(criteria.getValue().orgIds()).containsExactly("org-1");
    }

    @Test
    void exportRejectsUnknownTag() {
        assertThatThrownBy(() -> service.export(new UserExportQuery(null, null, null,
                null, null, null, null, null, null, null, "tag-9", "id"),
                currentUser, new ByteArrayOutputStream()))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User tag was not found");
    }

    @Test
    void exportFiltersByTagAndSelectedColumns() throws Exception {
        when(userTagStore.findById("tag-1", "inst-1"))
                .thenReturn(new UserTag("tag-1", "inst-1", "VIP", null, 1, "admin",
                        Instant.parse("2026-01-01T00:00:00Z")));

        service.export(new UserExportQuery(null, null, null, null, null, null,
                null, null, null, null, "tag-1", "username"), currentUser,
                new ByteArrayOutputStream());

        ArgumentCaptor<UserExportCriteria> criteria =
                ArgumentCaptor.forClass(UserExportCriteria.class);
        @SuppressWarnings("rawtypes")
        ArgumentCaptor<List> columns = ArgumentCaptor.forClass(List.class);
        verify(userExportRepository).stream(criteria.capture(), columns.capture(), any());
        assertThat(criteria.getValue().tagId()).isEqualTo("tag-1");
        assertThat(columns.getValue()).containsExactly(UserExportColumn.USERNAME);
    }
}