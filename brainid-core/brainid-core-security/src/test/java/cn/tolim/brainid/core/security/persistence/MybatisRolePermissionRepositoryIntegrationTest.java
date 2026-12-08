package cn.tolim.brainid.core.security.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.temporal.ChronoUnit;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.security.SecurityPostgresTestSupport;
import cn.tolim.brainid.core.security.error.SecurityErrorCodes;
import cn.tolim.brainid.core.security.repository.RolePermissionRepository;
import cn.tolim.brainid.core.security.role.Permission;
import cn.tolim.brainid.core.security.role.Role;
import cn.tolim.brainid.core.security.role.RoleStatus;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MybatisRolePermissionRepositoryIntegrationTest extends SecurityPostgresTestSupport {

    private static final long ACCOUNT_ID = 9001L;

    private SqlSession session;
    private RolePermissionRepository repository;

    @BeforeEach
    void setUp() throws SQLException {
        session = openSession();
        clearTables();
        repository = new MybatisRolePermissionRepository(
                session.getMapper(RoleMapper.class),
                session.getMapper(PermissionMapper.class),
                session.getMapper(AccountRoleMapper.class),
                session.getMapper(RolePermissionMapper.class),
                session.getMapper(AccountMapper.class));
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void createsRoleWithActiveStatusAndTimestamps() {
        Role role = repository.createRole("admin", "Administrator");

        assertThat(role.id()).isPositive();
        assertThat(role.code()).isEqualTo("admin");
        assertThat(role.name()).isEqualTo("Administrator");
        assertThat(role.status()).isEqualTo(RoleStatus.ACTIVE);
        assertThat(role.version()).isZero();
        assertThat(role.createdAt()).isNotNull();
        assertThat(role.updatedAt()).isEqualTo(role.createdAt());

        Role loaded = repository.findRoleByCode("admin").orElseThrow();
        assertThat(loaded.id()).isEqualTo(role.id());
        assertThat(loaded.code()).isEqualTo("admin");
        assertThat(loaded.name()).isEqualTo("Administrator");
        assertThat(loaded.status()).isEqualTo(RoleStatus.ACTIVE);
        assertThat(loaded.version()).isZero();
        assertThat(loaded.createdAt()).isEqualTo(role.createdAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loaded.updatedAt()).isEqualTo(role.updatedAt().truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void createsPermissionWithResourceAndAction() {
        Permission permission = repository.createPermission("audit:read", "Read audit", "audit", "read");

        assertThat(permission.id()).isPositive();
        assertThat(permission.code()).isEqualTo("audit:read");
        assertThat(permission.name()).isEqualTo("Read audit");
        assertThat(permission.resource()).isEqualTo("audit");
        assertThat(permission.action()).isEqualTo("read");
        assertThat(permission.version()).isZero();
        assertThat(permission.createdAt()).isNotNull();
    }

    @Test
    void findsNothingForUnknownRoleCode() {
        assertThat(repository.findRoleByCode("missing")).isEmpty();
    }

    @Test
    void listsRolesOrderedByCode() {
        repository.createRole("writer", "Writer");
        repository.createRole("admin", "Administrator");

        assertThat(repository.listRoles()).extracting(Role::code).containsExactly("admin", "writer");
    }

    @Test
    void resolvesAssignedRolesByAccountId() throws SQLException {
        insertAccount(ACCOUNT_ID, "alice");
        Role role = repository.createRole("auditor", "Auditor");
        repository.assignRoleToAccount(ACCOUNT_ID, role.id());

        assertThat(repository.findRolesByAccountId(ACCOUNT_ID))
                .extracting(Role::code)
                .containsExactly("auditor");
    }

    @Test
    void resolvesPermissionsGrantedThroughAssignedRole() throws SQLException {
        insertAccount(ACCOUNT_ID, "alice");
        Role role = repository.createRole("auditor", "Auditor");
        Permission permission = repository.createPermission("audit:read", "Read audit", "audit", "read");
        repository.assignRoleToAccount(ACCOUNT_ID, role.id());
        repository.grantPermissionToRole(role.id(), permission.id());

        assertThat(repository.findPermissionsByAccountId(ACCOUNT_ID))
                .extracting(Permission::code)
                .containsExactly("audit:read");
    }

    @Test
    void resolvesEachPermissionOnceWhenMultipleRolesGrantIt() throws SQLException {
        insertAccount(ACCOUNT_ID, "alice");
        Role reader = repository.createRole("reader", "Reader");
        Role auditor = repository.createRole("auditor", "Auditor");
        Permission permission = repository.createPermission("audit:read", "Read audit", "audit", "read");
        repository.assignRoleToAccount(ACCOUNT_ID, reader.id());
        repository.assignRoleToAccount(ACCOUNT_ID, auditor.id());
        repository.grantPermissionToRole(reader.id(), permission.id());
        repository.grantPermissionToRole(auditor.id(), permission.id());

        assertThat(repository.findPermissionsByAccountId(ACCOUNT_ID))
                .extracting(Permission::code)
                .containsExactly("audit:read");
    }

    @Test
    void ignoresDisabledRolesForAccountGrants() throws SQLException {
        insertAccount(ACCOUNT_ID, "alice");
        Role role = repository.createRole("auditor", "Auditor");
        Permission permission = repository.createPermission("audit:read", "Read audit", "audit", "read");
        repository.assignRoleToAccount(ACCOUNT_ID, role.id());
        repository.grantPermissionToRole(role.id(), permission.id());
        disableRole(role.id());

        assertThat(repository.findRolesByAccountId(ACCOUNT_ID)).isEmpty();
        assertThat(repository.findPermissionsByAccountId(ACCOUNT_ID)).isEmpty();
    }

    @Test
    void resolvesNoGrantsForAccountWithoutRoles() throws SQLException {
        insertAccount(ACCOUNT_ID, "alice");

        assertThat(repository.findRolesByAccountId(ACCOUNT_ID)).isEmpty();
        assertThat(repository.findPermissionsByAccountId(ACCOUNT_ID)).isEmpty();
    }

    @Test
    void rejectsDuplicateRoleCode() {
        repository.createRole("admin", "Administrator");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.createRole("admin", "Another administrator"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_CODE_TAKEN));
    }

    @Test
    void rejectsDuplicatePermissionCode() {
        repository.createPermission("audit:read", "Read audit", "audit", "read");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.createPermission("audit:read", "Read audit again", "audit", "read"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.PERMISSION_CODE_TAKEN));
    }

    @Test
    void rejectsRoleAssignmentForUnknownRole() throws SQLException {
        insertAccount(ACCOUNT_ID, "alice");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.assignRoleToAccount(ACCOUNT_ID, 999_999L))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_NOT_FOUND));
    }

    @Test
    void rejectsRoleAssignmentForUnknownAccount() {
        Role role = repository.createRole("auditor", "Auditor");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.assignRoleToAccount(424_242L, role.id()))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ACCOUNT_NOT_FOUND));
    }

    @Test
    void rejectsDuplicateRoleAssignment() throws SQLException {
        insertAccount(ACCOUNT_ID, "alice");
        Role role = repository.createRole("auditor", "Auditor");
        repository.assignRoleToAccount(ACCOUNT_ID, role.id());

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.assignRoleToAccount(ACCOUNT_ID, role.id()))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_ALREADY_ASSIGNED));
    }

    @Test
    void rejectsPermissionGrantForUnknownRole() {
        Permission permission = repository.createPermission("audit:read", "Read audit", "audit", "read");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.grantPermissionToRole(999_999L, permission.id()))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_NOT_FOUND));
    }

    @Test
    void rejectsPermissionGrantForUnknownPermission() {
        Role role = repository.createRole("auditor", "Auditor");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.grantPermissionToRole(role.id(), 999_999L))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.PERMISSION_NOT_FOUND));
    }

    @Test
    void rejectsDuplicatePermissionGrant() {
        Role role = repository.createRole("auditor", "Auditor");
        Permission permission = repository.createPermission("audit:read", "Read audit", "audit", "read");
        repository.grantPermissionToRole(role.id(), permission.id());

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.grantPermissionToRole(role.id(), permission.id()))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.PERMISSION_ALREADY_GRANTED));
    }

    private static void disableRole(long roleId) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "update brainid_roles set status = 'disabled' where id = ?")) {
            statement.setLong(1, roleId);
            statement.executeUpdate();
        }
    }
}