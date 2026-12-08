package cn.tolim.brainid.core.security.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Map;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import cn.dev33.satoken.dao.SaTokenDaoDefaultImpl;
import cn.dev33.satoken.stp.StpInterface;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.security.error.SecurityErrorCodes;
import cn.tolim.brainid.core.security.permission.RolePermissionSource;
import cn.tolim.brainid.core.security.permission.SaTokenPermissionAdapter;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SecurityAccessTest {

    private static final String SUBJECT = "user-1";

    private final LoginSessions sessions = new LoginSessions();
    private final SecurityAccess access = new SecurityAccess(sessions);
    private StpInterface previousStpInterface;

    @BeforeEach
    void setUp() {
        SaTokenContextMockUtil.setMockContext();
        SaManager.setSaTokenDao(new SaTokenDaoDefaultImpl());
        previousStpInterface = SaManager.getStpInterface();
        SaManager.setStpInterface(new SaTokenPermissionAdapter(new MapRolePermissionSource(
                Map.of(SUBJECT, List.of("user:read")),
                Map.of(SUBJECT, List.of("admin")))));
    }

    @AfterEach
    void tearDown() {
        SaManager.setStpInterface(previousStpInterface);
        SaTokenContextMockUtil.clearContext();
    }

    @Test
    void isLoggedInReflectsSession() {
        assertThat(access.isLoggedIn()).isFalse();

        sessions.login(SUBJECT);

        assertThat(access.isLoggedIn()).isTrue();
    }

    @Test
    void requireLoginIdReturnsCurrentSubject() {
        sessions.login(SUBJECT);

        assertThat(access.requireLoginId()).isEqualTo(SUBJECT);
    }

    @Test
    void requireLoginIdFailsWithoutLogin() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(access::requireLoginId)
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(SessionErrorCodes.LOGIN_REQUIRED);
                    assertThat(exception.getMessage()).isEqualTo("login required");
                });
    }

    @Test
    void hasPermissionReportsGrantedPermission() {
        sessions.login(SUBJECT);

        assertThat(access.hasPermission("user:read")).isTrue();
        assertThat(access.hasPermission("user:write")).isFalse();
    }

    @Test
    void requirePermissionPassesForGrantedPermission() {
        sessions.login(SUBJECT);

        assertThatCode(() -> access.requirePermission("user:read")).doesNotThrowAnyException();
    }

    @Test
    void requirePermissionDeniesMissingPermission() {
        sessions.login(SUBJECT);

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> access.requirePermission("user:write"))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.PERMISSION_DENIED);
                    assertThat(exception.getMessage()).isEqualTo("permission denied");
                });
    }

    @Test
    void hasRoleReportsGrantedRole() {
        sessions.login(SUBJECT);

        assertThat(access.hasRole("admin")).isTrue();
        assertThat(access.hasRole("operator")).isFalse();
    }

    @Test
    void requireRolePassesForGrantedRole() {
        sessions.login(SUBJECT);

        assertThatCode(() -> access.requireRole("admin")).doesNotThrowAnyException();
    }

    @Test
    void requireRoleDeniesMissingRole() {
        sessions.login(SUBJECT);

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> access.requireRole("operator"))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_DENIED);
                    assertThat(exception.getMessage()).isEqualTo("role denied");
                });
    }

    @Test
    void deniesPermissionWithoutLogin() {
        assertThat(access.hasPermission("user:read")).isFalse();
        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> access.requirePermission("user:read"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.PERMISSION_DENIED));
        assertThat(access.hasRole("admin")).isFalse();
        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> access.requireRole("admin"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_DENIED));
    }

    @Test
    void rejectsBlankPermission() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> access.hasPermission(" "))
                .withMessage("permission must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> access.requirePermission(" "))
                .withMessage("permission must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> access.hasPermission(null))
                .withMessage("permission must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> access.requirePermission(null))
                .withMessage("permission must not be blank");
    }

    @Test
    void rejectsBlankRole() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> access.hasRole(" "))
                .withMessage("role must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> access.requireRole(" "))
                .withMessage("role must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> access.hasRole(null))
                .withMessage("role must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> access.requireRole(null))
                .withMessage("role must not be blank");
    }

    private static final class MapRolePermissionSource implements RolePermissionSource {

        private final Map<String, List<String>> permissions;
        private final Map<String, List<String>> roles;

        private MapRolePermissionSource(Map<String, List<String>> permissions, Map<String, List<String>> roles) {
            this.permissions = permissions;
            this.roles = roles;
        }

        @Override
        public List<String> permissions(String loginId) {
            return permissions.getOrDefault(loginId, List.of());
        }

        @Override
        public List<String> roles(String loginId) {
            return roles.getOrDefault(loginId, List.of());
        }
    }
}