package cn.tolim.brainid.mgt.tenant.service;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.mgt.tenant.persistence.TenantIntegrationEntity;
import cn.tolim.brainid.mgt.tenant.persistence.TenantIntegrationMapper;
import cn.tolim.brainid.mgt.tenant.web.TenantIntegrationTestResult;
import cn.tolim.brainid.mgt.tenant.web.TenantIntegrationUpsertRequest;
import cn.tolim.brainid.mgt.tenant.web.TenantIntegrationView;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class TenantIntegrationService {

    private static final String DATA_KEY = "tenant-integrations";
    private static final Set<String> PROVIDERS = Set.of("feishu", "dingtalk");
    private static final Set<String> PURPOSES = Set.of("login", "sync");
    private static final Pattern CONFIG_KEY = Pattern.compile("[a-zA-Z][a-zA-Z0-9_.-]{0,63}");
    private static final int MAX_CONFIG_ENTRIES = 40;
    private static final int MAX_CONFIG_STRING = 500;

    private final TenantRepository tenants;
    private final TenantIntegrationMapper mapper;
    private final CryptoFacade crypto;
    private final TenantIntegrationTester tester;
    private final Clock clock;
    private final AuditRecorder audit;

    public TenantIntegrationService(
            TenantRepository tenants,
            TenantIntegrationMapper mapper,
            CryptoFacade crypto,
            TenantIntegrationTester tester,
            Clock clock,
            AuditRecorder audit) {
        this.tenants = tenants;
        this.mapper = mapper;
        this.crypto = crypto;
        this.tester = tester;
        this.clock = clock;
        this.audit = audit;
    }

    public List<TenantIntegrationView> list(long tenantId) {
        requireTenant(tenantId);
        return mapper.selectList(Wrappers.<TenantIntegrationEntity>lambdaQuery()
                        .eq(TenantIntegrationEntity::getTenantId, tenantId)
                        .orderByAsc(TenantIntegrationEntity::getProvider)
                        .orderByAsc(TenantIntegrationEntity::getPurpose))
                .stream()
                .map(TenantIntegrationService::toView)
                .toList();
    }

    public TenantIntegrationView upsert(
            long tenantId, String provider, String purpose, TenantIntegrationUpsertRequest request) {
        String normalizedProvider = enumValue("provider", provider, PROVIDERS);
        String normalizedPurpose = enumValue("purpose", purpose, PURPOSES);
        requireTenant(tenantId);
        String appId = text(request.appId());
        if (appId == null) {
            throw invalid("appId must not be blank");
        }
        TenantIntegrationEntity entity = find(tenantId, normalizedProvider, normalizedPurpose);
        String sealed = entity == null ? null : entity.getSecretSealed();
        String secret = text(request.secret());
        if (secret != null) {
            sealed = crypto.seal(DATA_KEY, secret);
        }
        if (sealed == null) {
            throw invalid("secret is required for a new integration");
        }
        if (entity == null) {
            entity = new TenantIntegrationEntity();
            entity.setTenantId(tenantId);
            entity.setProvider(normalizedProvider);
            entity.setPurpose(normalizedPurpose);
        }
        entity.setAppId(appId);
        entity.setSecretSealed(sealed);
        entity.setCorpId(text(request.corpId()));
        entity.setAgentId(text(request.agentId()));
        entity.setConfig(validateConfig(request.config()));
        entity.setEnabled(request.enabled());
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else if (mapper.updateById(entity) != 1) {
            throw new IllegalStateException("integration was modified concurrently: " + entity.getId());
        }
        audit.record("TENANT_INTEGRATION_UPDATED", AuditOutcome.SUCCESS, "tenant", Long.toString(tenantId),
                Map.of("provider", normalizedProvider, "purpose", normalizedPurpose,
                        "enabled", request.enabled()));
        return toView(entity);
    }

    public TenantIntegrationTestResult test(long tenantId, String provider, String purpose) {
        String normalizedProvider = enumValue("provider", provider, PROVIDERS);
        String normalizedPurpose = enumValue("purpose", purpose, PURPOSES);
        requireTenant(tenantId);
        TenantIntegrationEntity entity = find(tenantId, normalizedProvider, normalizedPurpose);
        if (entity == null) {
            throw new NotFoundException(
                    "TENANT_INTEGRATION_NOT_FOUND",
                    "integration is not configured: " + normalizedProvider + "/" + normalizedPurpose);
        }
        TenantIntegrationTester.Outcome outcome;
        try {
            String secret = crypto.open(entity.getSecretSealed());
            outcome = tester.test(normalizedProvider, entity.getAppId(), secret);
        } catch (CryptoException e) {
            outcome = new TenantIntegrationTester.Outcome(
                    false, "the stored secret cannot be decrypted with the current key provider");
        }
        Instant checkedAt = clock.instant();
        entity.setLastCheckedAt(checkedAt);
        entity.setLastError(outcome.ok() ? null : truncate(outcome.message()));
        mapper.updateById(entity);
        audit.record("TENANT_INTEGRATION_TESTED", outcome.ok() ? AuditOutcome.SUCCESS : AuditOutcome.FAILURE,
                "tenant", Long.toString(tenantId),
                Map.of("provider", normalizedProvider, "purpose", normalizedPurpose));
        return new TenantIntegrationTestResult(outcome.ok(), outcome.message(), checkedAt);
    }

    private TenantIntegrationEntity find(long tenantId, String provider, String purpose) {
        return mapper.selectOne(Wrappers.<TenantIntegrationEntity>lambdaQuery()
                .eq(TenantIntegrationEntity::getTenantId, tenantId)
                .eq(TenantIntegrationEntity::getProvider, provider)
                .eq(TenantIntegrationEntity::getPurpose, purpose));
    }

    private void requireTenant(long tenantId) {
        if (this.tenants.findById(tenantId).isEmpty()) {
            throw new NotFoundException("TENANT_NOT_FOUND", "tenant not found: " + tenantId);
        }
    }

    private static TenantIntegrationView toView(TenantIntegrationEntity entity) {
        return new TenantIntegrationView(
                entity.getProvider(),
                entity.getPurpose(),
                entity.getAppId(),
                entity.getSecretSealed() != null,
                entity.getCorpId(),
                entity.getAgentId(),
                entity.getConfig() == null ? Map.of() : entity.getConfig(),
                entity.isEnabled(),
                entity.getLastCheckedAt(),
                entity.getLastError(),
                entity.getUpdatedAt());
    }

    private static Map<String, Object> validateConfig(Map<String, Object> value) {
        if (value == null) {
            return Map.of();
        }
        if (value.size() > MAX_CONFIG_ENTRIES) {
            throw invalid("config must not have more than " + MAX_CONFIG_ENTRIES + " entries");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        value.forEach((key, entry) -> {
            if (key == null || !CONFIG_KEY.matcher(key).matches()) {
                throw invalid("config contains an invalid key");
            }
            if (entry instanceof String text) {
                if (text.length() > MAX_CONFIG_STRING) {
                    throw invalid("config." + key + " must not exceed " + MAX_CONFIG_STRING + " characters");
                }
                result.put(key, text);
            } else if (entry instanceof Number || entry instanceof Boolean) {
                result.put(key, entry);
            } else {
                throw invalid("config." + key + " must be a string, number or boolean");
            }
        });
        return result;
    }

    private static String enumValue(String field, String value, Set<String> allowed) {
        String normalized = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw invalid(field + " must be one of " + String.join(", ", allowed));
        }
        return normalized;
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}