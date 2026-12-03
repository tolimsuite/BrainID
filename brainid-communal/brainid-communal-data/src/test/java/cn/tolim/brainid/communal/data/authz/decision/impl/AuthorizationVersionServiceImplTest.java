package cn.tolim.brainid.communal.data.authz.decision.impl;

import cn.tolim.brainid.communal.data.authz.data.AuthzVersion;
import cn.tolim.brainid.communal.data.authz.data.AuthzVersionMapper;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthorizationVersionServiceImplTest {

    private static final String INST_ID = "inst-1";
    private static final String APP_ID = "app-1";

    private AuthzVersionMapper mapper;
    private AuthorizationVersionServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(AuthzVersionMapper.class);
        service = new AuthorizationVersionServiceImpl(
                mapper, Duration.ofSeconds(1));
    }

    @Test
    void readFailsClosedWhenTenantVersionIsMissing() {
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenReturn(null);

        assertThatThrownBy(() -> service.read(INST_ID, APP_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TENANT");
        verify(mapper, times(0)).insertVersion(
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void readFailsClosedWhenApplicationVersionIsMissing() {
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenReturn(version(AuthzVersionMapper.SCOPE_TENANT, INST_ID, 4));
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID))
                .thenReturn(null);

        assertThatThrownBy(() -> service.read(INST_ID, APP_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP");
        verify(mapper, times(0)).insertVersion(
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void readReturnsExistingVersions() {
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenReturn(version(AuthzVersionMapper.SCOPE_TENANT, INST_ID, 12));
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID))
                .thenReturn(version(AuthzVersionMapper.SCOPE_APP, APP_ID, 3));

        AuthorizationVersion result = service.read(INST_ID, APP_ID);

        assertThat(result).isEqualTo(new AuthorizationVersion(12, 3));
        verify(mapper, times(0)).insertVersion(
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void bumpTenantReturnsTenantVersionAndInvalidatesAllTenantKeys() {
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenReturn(
                        version(AuthzVersionMapper.SCOPE_TENANT, INST_ID, 1),
                        version(AuthzVersionMapper.SCOPE_TENANT, INST_ID, 2));
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID))
                .thenReturn(version(AuthzVersionMapper.SCOPE_APP, APP_ID, 4));
        when(mapper.bumpVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenReturn(2L);
        service.read(INST_ID, APP_ID);

        AuthorizationVersion bumped = service.bumpTenant(INST_ID);
        AuthorizationVersion reread = service.read(INST_ID, APP_ID);

        assertThat(bumped).isEqualTo(new AuthorizationVersion(2, 0));
        assertThat(reread).isEqualTo(new AuthorizationVersion(2, 4));
        verify(mapper, times(2)).findVersion(
                INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID);
    }

    @Test
    void bumpAppReturnsBothCurrentVersionsAndInvalidatesTheAppKey() {
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenReturn(version(AuthzVersionMapper.SCOPE_TENANT, INST_ID, 2));
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID))
                .thenReturn(
                        version(AuthzVersionMapper.SCOPE_APP, APP_ID, 3),
                        version(AuthzVersionMapper.SCOPE_APP, APP_ID, 4));
        when(mapper.bumpVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID))
                .thenReturn(4L);
        service.read(INST_ID, APP_ID);

        AuthorizationVersion bumped = service.bumpApp(INST_ID, APP_ID);
        AuthorizationVersion reread = service.read(INST_ID, APP_ID);

        assertThat(bumped).isEqualTo(new AuthorizationVersion(2, 4));
        assertThat(reread).isEqualTo(new AuthorizationVersion(2, 4));
        verify(mapper, times(2)).findVersion(
                INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID);
    }

    @Test
    void bumpAllBumpsBothScopes() {
        when(mapper.bumpVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenReturn(3L);
        when(mapper.bumpVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID))
                .thenReturn(7L);
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenReturn(version(AuthzVersionMapper.SCOPE_TENANT, INST_ID, 3));
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID))
                .thenReturn(version(AuthzVersionMapper.SCOPE_APP, APP_ID, 7));

        AuthorizationVersion bumped = service.bumpAll(INST_ID, APP_ID);

        assertThat(bumped).isEqualTo(new AuthorizationVersion(3, 7));
        verify(mapper).bumpVersion(
                INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID);
        verify(mapper).bumpVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID);
    }

    @Test
    void databaseFailurePropagates() {
        DataAccessResourceFailureException failure =
                new DataAccessResourceFailureException("database is unavailable");
        when(mapper.findVersion(INST_ID, AuthzVersionMapper.SCOPE_TENANT, INST_ID))
                .thenThrow(failure);

        assertThatThrownBy(() -> service.read(INST_ID, APP_ID))
                .isSameAs(failure);
    }

    @Test
    void invalidBumpResultFailsClosed() {
        when(mapper.bumpVersion(INST_ID, AuthzVersionMapper.SCOPE_APP, APP_ID))
                .thenReturn(0L);

        assertThatThrownBy(() -> service.bumpApp(INST_ID, APP_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("invalid value");
    }

    @Test
    void blankIdentifiersAreRejected() {
        assertThatThrownBy(() -> service.read(" ", APP_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("instId");
        assertThatThrownBy(() -> service.read(INST_ID, ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("appId");
    }

    @Test
    void nonPositiveCacheTtlIsRejected() {
        assertThatThrownBy(() -> new AuthorizationVersionServiceImpl(
                mapper, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("version-ttl");
    }

    private static AuthzVersion version(String scope, String scopeId, long version) {
        return new AuthzVersion(INST_ID, scope, scopeId, version);
    }
}
