package cn.tolim.brainid.mgt.integration.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.integration.persistence.PlatformLoginSettingsEntity;
import cn.tolim.brainid.mgt.integration.persistence.PlatformLoginSettingsMapper;
import cn.tolim.brainid.mgt.integration.web.PlatformLoginSettingsUpdateRequest;
import cn.tolim.brainid.mgt.integration.web.PlatformLoginSettingsView;

public final class PlatformLoginSettingsService {

    private static final long SINGLETON_ID = 1L;
    private static final List<String> SUPPORTED = List.of("feishu", "dingtalk");

    private final PlatformLoginSettingsMapper mapper;
    private final AuditRecorder audit;

    public PlatformLoginSettingsService(PlatformLoginSettingsMapper mapper, AuditRecorder audit) {
        this.mapper = mapper;
        this.audit = audit;
    }

    public PlatformLoginSettingsView get() {
        PlatformLoginSettingsEntity entity = mapper.selectById(SINGLETON_ID);
        if (entity == null) {
            return new PlatformLoginSettingsView(SUPPORTED, SUPPORTED);
        }
        return toView(entity.getSettings());
    }

    public PlatformLoginSettingsView update(PlatformLoginSettingsUpdateRequest request) {
        List<String> enabled = validateEnabled(request.enabledProviders());
        List<String> order = validateOrder(request.providerOrder());
        Map<String, Object> settings = Map.of(
                "enabledProviders", enabled,
                "providerOrder", order);
        PlatformLoginSettingsEntity entity = mapper.selectById(SINGLETON_ID);
        if (entity == null) {
            entity = new PlatformLoginSettingsEntity();
            entity.setId(SINGLETON_ID);
            entity.setSettings(settings);
            mapper.insert(entity);
        } else {
            entity.setSettings(settings);
            if (mapper.updateById(entity) != 1) {
                throw new IllegalStateException("platform login settings were modified concurrently");
            }
        }
        audit.record("PLATFORM_LOGIN_SETTINGS_UPDATED", AuditOutcome.SUCCESS, "platform", "login",
                Map.of("enabledProviders", enabled, "providerOrder", order));
        return new PlatformLoginSettingsView(enabled, order);
    }

    private static PlatformLoginSettingsView toView(Map<String, Object> settings) {
        if (settings == null
                || (!settings.containsKey("enabledProviders") && !settings.containsKey("providerOrder"))) {
            return new PlatformLoginSettingsView(SUPPORTED, SUPPORTED);
        }
        List<String> enabled = normalizeEnabled(stringList(settings.get("enabledProviders")));
        List<String> order = normalizeOrder(stringList(settings.get("providerOrder")));
        return new PlatformLoginSettingsView(enabled, order);
    }

    private static List<String> validateEnabled(List<String> values) {
        if (values == null) {
            throw invalid("enabledProviders must not be null");
        }
        List<String> enabled = new ArrayList<>(new LinkedHashSet<>(values));
        if (enabled.size() != values.size()) {
            throw invalid("enabledProviders must not contain duplicates");
        }
        if (!SUPPORTED.containsAll(enabled)) {
            throw invalid("enabledProviders contains an unsupported provider");
        }
        return List.copyOf(enabled);
    }

    private static List<String> validateOrder(List<String> values) {
        if (values == null || values.size() != SUPPORTED.size()) {
            throw invalid("providerOrder must contain every supported provider");
        }
        List<String> order = new ArrayList<>(new LinkedHashSet<>(values));
        if (order.size() != values.size() || !order.containsAll(SUPPORTED)) {
            throw invalid("providerOrder must contain each supported provider exactly once");
        }
        return List.copyOf(order);
    }

    private static List<String> normalizeEnabled(List<String> stored) {
        return stored.stream()
                .filter(SUPPORTED::contains)
                .distinct()
                .toList();
    }

    private static List<String> normalizeOrder(List<String> stored) {
        List<String> order = new ArrayList<>(stored.stream()
                .filter(SUPPORTED::contains)
                .distinct()
                .toList());
        for (String provider : SUPPORTED) {
            if (!order.contains(provider)) {
                order.add(provider);
            }
        }
        return List.copyOf(order);
    }

    private static List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(Objects::nonNull)
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .toList();
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}