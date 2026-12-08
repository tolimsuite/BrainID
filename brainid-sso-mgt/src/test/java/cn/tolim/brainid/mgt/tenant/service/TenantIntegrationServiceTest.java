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
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.mgt.tenant.persistence.TenantIntegrationEntity;
import cn.tolim.brainid.mgt.tenant.persistence.TenantIntegrationMapper;
import cn.tolim.brainid.mgt.tenant.web.TenantIntegrationUpsertRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TenantIntegrationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    private static final Tenant TENANT = new Tenant(
            1L, TenantCode.of("acme"), "Acme", TenantStatus.ACTIVE, NOW, NOW, 0);

    private final TenantRepository tenants = mock(TenantRepository.class);
    private final TenantIntegrationMapper mapper = mock(TenantIntegrationMapper.class);
    private final CryptoFacade crypto = CryptoFacade.create();
    private final RecordingTester tester = new RecordingTester();
    private final AuditRecorder audit = mock(AuditRecorder.class);
    private final TenantIntegrationService service = new TenantIntegrationService(
            tenants, mapper, crypto, tester, Clock.fixed(NOW, ZoneOffset.UTC), audit);

    @AfterEach
    void closeCrypto() {
        crypto.close();
    }

    @Test
    void sealsTheSecretAndNeverExposesIt() {
        when(tenants.findById(1L)).thenReturn(Optional.of(TENANT));
        when(mapper.selectOne(any())).thenReturn(null);
        when(mapper.insert(any(TenantIntegrationEntity.class))).thenReturn(1);

        var view = service.upsert(1L, "feishu", "login", new TenantIntegrationUpsertRequest(
                "cli_test", "feishu-secret", null, null,
                Map.of("redirectUri", "https://example.com/callback"), true));

        ArgumentCaptor<TenantIntegrationEntity> captor =
                ArgumentCaptor.forClass(TenantIntegrationEntity.class);
        verify(mapper).insert(captor.capture());
        TenantIntegrationEntity stored = captor.getValue();
        assertThat(stored.getSecretSealed()).isNotNull().isNotEqualTo("feishu-secret");
        assertThat(crypto.open(stored.getSecretSealed())).isEqualTo("feishu-secret");
        assertThat(view.hasSecret()).isTrue();
        assertThat(view.appId()).isEqualTo("cli_test");
        assertThat(view.enabled()).isTrue();
    }

    @Test
    void keepsTheStoredSecretWhenTheUpdateOmitsIt() {
        TenantIntegrationEntity existing = new TenantIntegrationEntity();
        existing.setId(10L);
        existing.setTenantId(1L);
        existing.setProvider("dingtalk");
        existing.setPurpose("sync");
        existing.setAppId("old-client");
        existing.setSecretSealed(crypto.seal("tenant-integrations", "existing-secret"));
        existing.setEnabled(true);
        existing.setVersion(0);
        when(tenants.findById(1L)).thenReturn(Optional.of(TENANT));
        when(mapper.selectOne(any())).thenReturn(existing);
        when(mapper.updateById(any(TenantIntegrationEntity.class))).thenReturn(1);

        service.upsert(1L, "dingtalk", "sync", new TenantIntegrationUpsertRequest(
                "new-client", "", "corp-1", "agent-1", Map.of("rootDeptId", "1"), false));

        assertThat(existing.getAppId()).isEqualTo("new-client");
        assertThat(crypto.open(existing.getSecretSealed())).isEqualTo("existing-secret");
        assertThat(existing.isEnabled()).isFalse();
    }

    @Test
    void testsTheStoredCredentials() {
        TenantIntegrationEntity existing = new TenantIntegrationEntity();
        existing.setId(10L);
        existing.setTenantId(1L);
        existing.setProvider("feishu");
        existing.setPurpose("login");
        existing.setAppId("cli_test");
        existing.setSecretSealed(crypto.seal("tenant-integrations", "feishu-secret"));
        existing.setVersion(0);
        when(tenants.findById(1L)).thenReturn(Optional.of(TENANT));
        when(mapper.selectOne(any())).thenReturn(existing);
        when(mapper.updateById(any(TenantIntegrationEntity.class))).thenReturn(1);

        var result = service.test(1L, "feishu", "login");

        assertThat(result.ok()).isTrue();
        assertThat(result.checkedAt()).isEqualTo(NOW);
        assertThat(tester.provider).isEqualTo("feishu");
        assertThat(tester.appId).isEqualTo("cli_test");
        assertThat(tester.secret).isEqualTo("feishu-secret");
        assertThat(existing.getLastCheckedAt()).isEqualTo(NOW);
        assertThat(existing.getLastError()).isNull();
    }

    @Test
    void rejectsUnsupportedProviders() {
        assertThatThrownBy(() -> service.upsert(1L, "wechat", "login",
                new TenantIntegrationUpsertRequest("app", "secret", null, null, Map.of(), true)))
                .isInstanceOf(ValidationException.class);
    }

    private static final class RecordingTester implements TenantIntegrationTester {

        private String provider;
        private String appId;
        private String secret;

        @Override
        public Outcome test(String provider, String appId, String secret) {
            this.provider = provider;
            this.appId = appId;
            this.secret = secret;
            return new Outcome(true, "ok");
        }
    }
}