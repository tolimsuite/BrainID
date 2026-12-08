package cn.tolim.brainid.core.security.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import cn.dev33.satoken.dao.SaTokenDaoDefaultImpl;
import cn.dev33.satoken.stp.StpInterface;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.core.security.annotation.RequiresPermission;
import cn.tolim.brainid.core.security.annotation.RequiresRole;
import cn.tolim.brainid.core.security.error.SecurityErrorCodes;
import cn.tolim.brainid.core.security.permission.RolePermissionSource;
import cn.tolim.brainid.core.security.permission.SaTokenPermissionAdapter;
import cn.tolim.brainid.core.session.login.LoginSessions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

class PermissionAspectTest {

    private static final String SUBJECT = "42";

    private final LoginSessions sessions = new LoginSessions();
    private final SecurityAccess access = new SecurityAccess(sessions);
    private StpInterface previousStpInterface;

    @BeforeEach
    void setUp() {
        SaTokenContextMockUtil.setMockContext();
        SaManager.setSaTokenDao(new SaTokenDaoDefaultImpl());
        previousStpInterface = SaManager.getStpInterface();
        SaManager.setStpInterface(new SaTokenPermissionAdapter(new FixedRolePermissionSource()));
    }

    @AfterEach
    void tearDown() {
        SaManager.setStpInterface(previousStpInterface);
        SaTokenContextMockUtil.clearContext();
    }

    @Test
    void invokesMethodWithGrantedPermission() {
        sessions.login(SUBJECT);
        SecuredService service = proxy();

        assertThat(service.read()).isEqualTo("read");
        assertThat(service.invocations()).isEqualTo(1);
    }

    @Test
    void deniesMethodWithoutGrantedPermission() {
        sessions.login(SUBJECT);
        SecuredService service = proxy();

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(service::write)
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.PERMISSION_DENIED));
        assertThat(service.invocations()).isZero();
    }

    @Test
    void invokesMethodWithGrantedRole() {
        sessions.login(SUBJECT);
        SecuredService service = proxy();

        assertThat(service.admin()).isEqualTo("admin");
        assertThat(service.invocations()).isEqualTo(1);
    }

    @Test
    void deniesMethodWithoutGrantedRole() {
        sessions.login(SUBJECT);
        SecuredService service = proxy();

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(service::operate)
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_DENIED));
        assertThat(service.invocations()).isZero();
    }

    @Test
    void deniesAnnotatedMethodWithoutLogin() {
        SecuredService service = proxy();

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(service::read)
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.PERMISSION_DENIED));
        assertThat(service.invocations()).isZero();
    }

    @Test
    void propagatesTargetException() {
        sessions.login(SUBJECT);
        SecuredService service = proxy();

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(service::failing)
                .withMessage("boom");
        assertThat(service.invocations()).isEqualTo(1);
    }

    private SecuredService proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new SecuredService());
        factory.addAspect(new PermissionAspect(access));
        return factory.getProxy();
    }

    public static class SecuredService {

        private int invocations;

        public int invocations() {
            return invocations;
        }

        @RequiresPermission("user:read")
        public String read() {
            invocations++;
            return "read";
        }

        @RequiresPermission("user:write")
        public String write() {
            invocations++;
            return "write";
        }

        @RequiresRole("admin")
        public String admin() {
            invocations++;
            return "admin";
        }

        @RequiresRole("operator")
        public String operate() {
            invocations++;
            return "operate";
        }

        @RequiresPermission("user:read")
        public String failing() {
            invocations++;
            throw new IllegalStateException("boom");
        }
    }

    private static final class FixedRolePermissionSource implements RolePermissionSource {

        @Override
        public List<String> permissions(String loginId) {
            return List.of("user:read");
        }

        @Override
        public List<String> roles(String loginId) {
            return List.of("admin");
        }
    }
}