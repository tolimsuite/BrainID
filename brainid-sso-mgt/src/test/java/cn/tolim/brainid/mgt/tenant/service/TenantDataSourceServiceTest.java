package cn.tolim.brainid.mgt.tenant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import javax.sql.DataSource;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.mgt.tenant.persistence.TenantDataSourceEntity;
import cn.tolim.brainid.mgt.tenant.persistence.TenantDataSourceMapper;
import cn.tolim.brainid.mgt.tenant.web.TenantDataSourceUpsertRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TenantDataSourceServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final Tenant TENANT = new Tenant(
            1L, TenantCode.of("acme"), "Acme", TenantStatus.ACTIVE, NOW, NOW, 0);

    private final TenantRepository tenants = mock(TenantRepository.class);
    private final TenantDataSourceMapper mapper = mock(TenantDataSourceMapper.class);
    private final CryptoFacade crypto = CryptoFacade.create();
    private final TenantDataSourceRegistry registry = mock(TenantDataSourceRegistry.class);
    private final TenantDatabaseMigrator migrator = mock(TenantDatabaseMigrator.class);
    private final DataSource dataSource = mock(DataSource.class);
    private final AuditRecorder audit = mock(AuditRecorder.class);
    private final TenantDataSourceService service = new TenantDataSourceService(
            tenants, mapper, crypto, registry, migrator, dataSource, Clock.fixed(NOW, ZoneOffset.UTC), audit);

    @AfterEach
    void closeCrypto() {
        crypto.close();
    }

    @Test
    void sealsThePasswordAndStartsAsADraft() {
        when(tenants.findById(1L)).thenReturn(Optional.of(TENANT));
        when(mapper.selectOne(any())).thenReturn(null);
        when(mapper.insert(any(TenantDataSourceEntity.class))).thenReturn(1);

        var view = service.upsert(1L, new TenantDataSourceUpsertRequest(
                "db.internal", 5432, "tenant_acme", null, "app", "pg-secret",
                "prefer", 10, 1, 5000));

        ArgumentCaptor<TenantDataSourceEntity> captor =
                ArgumentCaptor.forClass(TenantDataSourceEntity.class);
        verify(mapper).insert(captor.capture());
        TenantDataSourceEntity stored = captor.getValue();
        assertThat(stored.getPasswordSealed()).isNotEqualTo("pg-secret");
        assertThat(crypto.open(stored.getPasswordSealed())).isEqualTo("pg-secret");
        assertThat(stored.getStatus()).isEqualTo("draft");
        assertThat(stored.isEnabled()).isFalse();
        assertThat(view.configured()).isTrue();
        assertThat(view.hasPassword()).isTrue();
    }

    @Test
    void keepsTheStoredPasswordWhenTheUpdateOmitsIt() {
        TenantDataSourceEntity existing = new TenantDataSourceEntity();
        existing.setId(10L);
        existing.setTenantId(1L);
        existing.setHost("old.internal");
        existing.setPort(5432);
        existing.setDatabaseName("tenant_acme");
        existing.setUsername("app");
        existing.setPasswordSealed(crypto.seal("tenant-data-sources", "pg-secret"));
        existing.setSslMode("prefer");
        existing.setPoolMax(10);
        existing.setPoolMin(1);
        existing.setConnectTimeoutMs(5000);
        existing.setStatus("draft");
        existing.setVersion(0);
        when(tenants.findById(1L)).thenReturn(Optional.of(TENANT));
        when(mapper.selectOne(any())).thenReturn(existing);
        when(mapper.updateById(any(TenantDataSourceEntity.class))).thenReturn(1);

        service.upsert(1L, new TenantDataSourceUpsertRequest(
                "new.internal", 5432, "tenant_acme", "public", "app", "",
                "require", 20, 2, 6000));

        assertThat(existing.getHost()).isEqualTo("new.internal");
        assertThat(crypto.open(existing.getPasswordSealed())).isEqualTo("pg-secret");
        assertThat(existing.getStatus()).isEqualTo("draft");
        assertThat(existing.isEnabled()).isFalse();
    }

    @Test
    void rejectsEnablingBeforeMigration() {
        TenantDataSourceEntity existing = new TenantDataSourceEntity();
        existing.setTenantId(1L);
        existing.setStatus("draft");
        when(tenants.findById(1L)).thenReturn(Optional.of(TENANT));
        when(mapper.selectOne(any())).thenReturn(existing);

        assertThatThrownBy(() -> service.setEnabled(1L, true))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void reportsDisabledRoutingWithoutQuerying() {
        TenantDataSourceEntity existing = new TenantDataSourceEntity();
        existing.setTenantId(1L);
        existing.setDatabaseName("tenant_acme");
        existing.setStatus("ready");
        existing.setEnabled(false);
        when(tenants.findById(1L)).thenReturn(Optional.of(TENANT));
        when(mapper.selectOne(any())).thenReturn(existing);

        var result = service.routingCheck(1L);

        assertThat(result.enabled()).isFalse();
        assertThat(result.matched()).isFalse();
        assertThat(result.expectedDatabase()).isEqualTo("tenant_acme");
    }
}