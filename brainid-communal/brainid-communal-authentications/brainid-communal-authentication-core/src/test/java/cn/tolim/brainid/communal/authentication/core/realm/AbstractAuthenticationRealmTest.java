package cn.tolim.brainid.communal.authentication.core.realm;

import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.RoleGrantQuery;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AbstractAuthenticationRealmTest {

    @Test
    void grantAuthorityKeepsDirectAuthoritiesAndAddsGroupGrantedRoles() {
        LoginService loginService = mock(LoginService.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        AbstractAuthenticationRealm realm = realm(loginService, jdbcTemplate);
        UserInfo user = user();
        when(loginService.grantAuthority(user)).thenReturn(Set.of(
                new SimpleGrantedAuthority("ROLE_USER"),
                new SimpleGrantedAuthority("group-1")));
        when(jdbcTemplate.query(anyString(), any(RowMapper.class),
                any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of(
                        new RoleGrantQuery.RoleGrant("role-1", "ROLE_MANAGERS"),
                        new RoleGrantQuery.RoleGrant("role-2", "AUDITOR")));

        Set<GrantedAuthority> authorities = realm.grantAuthority(user);

        assertThat(authorities).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_USER", "group-1", "role-1",
                        "ROLE_MANAGERS", "role-2");
    }

    @Test
    void grantAuthorityWithoutGrantedRolesKeepsTheDirectAuthorities() {
        LoginService loginService = mock(LoginService.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        AbstractAuthenticationRealm realm = realm(loginService, jdbcTemplate);
        UserInfo user = user();
        when(loginService.grantAuthority(user)).thenReturn(Set.of(
                new SimpleGrantedAuthority("ROLE_USER")));
        when(jdbcTemplate.query(anyString(), any(RowMapper.class),
                any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());

        Set<GrantedAuthority> authorities = realm.grantAuthority(user);

        assertThat(authorities).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_USER");
    }

    private static AbstractAuthenticationRealm realm(LoginService loginService,
                                                     JdbcTemplate jdbcTemplate) {
        AbstractAuthenticationRealm realm = new AbstractAuthenticationRealm(jdbcTemplate) {
            @Override
            public boolean passwordMatches(UserInfo userInfo, String password) {
                return false;
            }
        };
        realm.loginService = loginService;
        return realm;
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        return user;
    }
}