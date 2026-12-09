package cn.tolim.brainid.mgt.verification.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.verification.persistence.VerificationChannelSelectionEntity;
import cn.tolim.brainid.mgt.verification.persistence.VerificationChannelSelectionMapper;
import cn.tolim.brainid.mgt.verification.persistence.VerificationProviderConfigEntity;
import cn.tolim.brainid.mgt.verification.persistence.VerificationProviderConfigMapper;
import cn.tolim.brainid.mgt.verification.web.ChannelSettingsView;
import cn.tolim.brainid.mgt.verification.web.ProviderSettingsView;
import cn.tolim.brainid.mgt.verification.web.VerificationProviderTestResult;
import cn.tolim.brainid.mgt.verification.web.VerificationProviderUpdateRequest;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import tools.jackson.databind.json.JsonMapper;

public class VerificationChannelSettingsService {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String DATA_KEY = "verification-channels";
    private static final int MAX_VALUE_LENGTH = 500;

    private static final Map<String, List<String>> CHANNELS = Map.of(
            "sms", List.of("aliyun", "tencent"),
            "email", List.of("smtp", "directmail", "ses"));

    private static final Map<String, List<String>> CONFIG_FIELDS = Map.ofEntries(
            Map.entry("sms:aliyun", List.of("signature", "templateCode")),
            Map.entry("sms:tencent", List.of("region", "sdkAppId", "signature", "templateId")),
            Map.entry("email:smtp",
                    List.of("host", "port", "encryption", "account", "fromAddress", "fromName")),
            Map.entry("email:directmail", List.of("fromAddress", "fromName")),
            Map.entry("email:ses", List.of("region", "fromAddress", "templateId")));

    private static final Set<String> OPTIONAL_CONFIG = Set.of("fromName");

    private static final Map<String, List<String>> SECRET_FIELDS = Map.ofEntries(
            Map.entry("sms:aliyun", List.of("accessKeyId", "accessKeySecret")),
            Map.entry("sms:tencent", List.of("secretId", "secretKey")),
            Map.entry("email:smtp", List.of("password")),
            Map.entry("email:directmail", List.of("accessKeyId", "accessKeySecret")),
            Map.entry("email:ses", List.of("secretId", "secretKey")));

    private final VerificationChannelSelectionMapper selections;
    private final VerificationProviderConfigMapper configs;
    private final CryptoFacade crypto;
    private final AuditRecorder audit;

    public VerificationChannelSettingsService(
            VerificationChannelSelectionMapper selections,
            VerificationProviderConfigMapper configs,
            CryptoFacade crypto,
            AuditRecorder audit) {
        this.selections = selections;
        this.configs = configs;
        this.crypto = crypto;
        this.audit = audit;
    }

    public ChannelSettingsView get(String channel) {
        String normalizedChannel = channel(channel);
        String selected = selectedProvider(normalizedChannel);
        Map<String, VerificationProviderConfigEntity> stored = new LinkedHashMap<>();
        for (VerificationProviderConfigEntity entity : configs.selectList(
                Wrappers.<VerificationProviderConfigEntity>lambdaQuery()
                        .eq(VerificationProviderConfigEntity::getChannel, normalizedChannel))) {
            stored.put(entity.getProvider(), entity);
        }
        List<ProviderSettingsView> providers = new ArrayList<>();
        for (String provider : CHANNELS.get(normalizedChannel)) {
            VerificationProviderConfigEntity entity = stored.get(provider);
            Map<String, String> config = viewConfig(normalizedChannel, provider, entity);
            boolean hasSecret = entity != null
                    && entity.getSecretSealed() != null
                    && !entity.getSecretSealed().isBlank();
            providers.add(new ProviderSettingsView(
                    provider,
                    configured(normalizedChannel, provider, config, hasSecret),
                    hasSecret,
                    config,
                    entity == null ? null : entity.getLastCheckedAt(),
                    entity == null ? null : entity.getLastError()));
        }
        return new ChannelSettingsView(normalizedChannel, selected, providers);
    }

    public ChannelSettingsView select(String channel, String provider) {
        String normalizedChannel = channel(channel);
        String normalizedProvider = provider(normalizedChannel, provider);
        VerificationChannelSelectionEntity entity = selections.selectById(normalizedChannel);
        if (entity == null) {
            entity = new VerificationChannelSelectionEntity();
            entity.setChannel(normalizedChannel);
            entity.setProvider(normalizedProvider);
            selections.insert(entity);
        } else {
            entity.setProvider(normalizedProvider);
            if (selections.updateById(entity) != 1) {
                throw new IllegalStateException("verification channel selection was modified concurrently");
            }
        }
        audit.record("VERIFICATION_CHANNEL_UPDATED", AuditOutcome.SUCCESS, "verification",
                normalizedChannel, Map.of("provider", normalizedProvider));
        return get(normalizedChannel);
    }

    public ProviderSettingsView updateProvider(
            String channel, String provider, VerificationProviderUpdateRequest request) {
        String normalizedChannel = channel(channel);
        String normalizedProvider = provider(normalizedChannel, provider);
        String key = normalizedChannel + ":" + normalizedProvider;
        List<String> configFields = CONFIG_FIELDS.getOrDefault(key, List.of());
        List<String> secretFields = SECRET_FIELDS.getOrDefault(key, List.of());

        Map<String, String> config = cleanConfig(normalizedProvider, configFields, request.config());
        for (String field : configFields) {
            if (!OPTIONAL_CONFIG.contains(field) && !config.containsKey(field)) {
                throw invalid("config." + field + " is required");
            }
        }

        VerificationProviderConfigEntity entity = find(normalizedChannel, normalizedProvider);
        String sealed = entity == null ? null : entity.getSecretSealed();
        Map<String, String> secrets = cleanSecrets(secretFields, request.secrets());
        if (!secrets.isEmpty()) {
            if (!secrets.keySet().containsAll(secretFields)) {
                throw invalid("every secret field must be provided together");
            }
            sealed = crypto.seal(DATA_KEY, JSON.writeValueAsString(secrets));
        }
        if (!secretFields.isEmpty() && (sealed == null || sealed.isBlank())) {
            throw invalid("secrets are required for the first save of this provider");
        }

        if (entity == null) {
            entity = new VerificationProviderConfigEntity();
            entity.setChannel(normalizedChannel);
            entity.setProvider(normalizedProvider);
        }
        entity.setConfig(new LinkedHashMap<>(config));
        entity.setSecretSealed(sealed);
        entity.setLastError(null);
        if (entity.getId() == null) {
            configs.insert(entity);
        } else if (configs.updateById(entity) != 1) {
            throw new IllegalStateException("verification provider config was modified concurrently");
        }
        audit.record("VERIFICATION_PROVIDER_UPDATED", AuditOutcome.SUCCESS, "verification",
                normalizedChannel + "/" + normalizedProvider,
                Map.of("channel", normalizedChannel, "provider", normalizedProvider,
                        "fields", List.copyOf(config.keySet())));
        return get(normalizedChannel).providers().stream()
                .filter(view -> view.provider().equals(normalizedProvider))
                .findFirst()
                .orElseThrow();
    }

    public VerificationProviderTestResult test(String channel, String provider) {
        String normalizedChannel = channel(channel);
        String normalizedProvider = provider(normalizedChannel, provider);
        VerificationProviderConfigEntity entity = find(normalizedChannel, normalizedProvider);
        if (entity == null) {
            throw invalid("save the provider configuration before testing");
        }
        Map<String, String> config = viewConfig(normalizedChannel, normalizedProvider, entity);
        boolean hasSecret = entity.getSecretSealed() != null && !entity.getSecretSealed().isBlank();
        List<String> missing = new ArrayList<>();
        for (String field : CONFIG_FIELDS.getOrDefault(
                normalizedChannel + ":" + normalizedProvider, List.of())) {
            if (!OPTIONAL_CONFIG.contains(field) && !config.containsKey(field)) {
                missing.add(field);
            }
        }
        if (!SECRET_FIELDS.getOrDefault(
                normalizedChannel + ":" + normalizedProvider, List.of()).isEmpty() && !hasSecret) {
            missing.add("secret");
        }
        boolean ok = missing.isEmpty() && secretReadable(entity);
        String message = ok
                ? "configuration is complete; real delivery is not wired to this console yet"
                : "configuration is incomplete: " + String.join(", ", missing);
        Instant checkedAt = Instant.now();
        entity.setLastCheckedAt(checkedAt);
        entity.setLastError(ok ? null : message);
        configs.updateById(entity);
        audit.record("VERIFICATION_PROVIDER_TESTED",
                ok ? AuditOutcome.SUCCESS : AuditOutcome.FAILURE, "verification",
                normalizedChannel + "/" + normalizedProvider,
                Map.of("channel", normalizedChannel, "provider", normalizedProvider, "ok", ok));
        return new VerificationProviderTestResult(ok, message, checkedAt);
    }

    private boolean secretReadable(VerificationProviderConfigEntity entity) {
        if (entity.getSecretSealed() == null || entity.getSecretSealed().isBlank()) {
            return true;
        }
        try {
            crypto.open(entity.getSecretSealed());
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean configured(
            String channel, String provider, Map<String, String> config, boolean hasSecret) {
        List<String> fields = CONFIG_FIELDS.getOrDefault(channel + ":" + provider, List.of());
        for (String field : fields) {
            if (!OPTIONAL_CONFIG.contains(field) && !config.containsKey(field)) {
                return false;
            }
        }
        return SECRET_FIELDS.getOrDefault(channel + ":" + provider, List.of()).isEmpty() || hasSecret;
    }

    private static Map<String, String> viewConfig(
            String channel, String provider, VerificationProviderConfigEntity entity) {
        Map<String, String> result = new LinkedHashMap<>();
        List<String> fields = CONFIG_FIELDS.getOrDefault(channel + ":" + provider, List.of());
        if (entity != null && entity.getConfig() != null) {
            for (String field : fields) {
                Object value = entity.getConfig().get(field);
                if (value != null && !value.toString().isBlank()) {
                    result.put(field, value.toString());
                }
            }
        }
        if ("email".equals(channel) && "ses".equals(provider) && !result.containsKey("region")) {
            result.put("region", "ap-guangzhou");
        }
        return result;
    }

    private static Map<String, String> cleanConfig(
            String provider, List<String> allowed, Map<String, String> raw) {
        Map<String, String> result = new LinkedHashMap<>();
        if (raw == null) {
            return result;
        }
        for (Map.Entry<String, String> entry : raw.entrySet()) {
            if (!allowed.contains(entry.getKey())) {
                throw invalid("unknown config field: " + entry.getKey());
            }
            String value = text(entry.getValue());
            if (value == null) {
                continue;
            }
            if (value.length() > MAX_VALUE_LENGTH) {
                throw invalid("config." + entry.getKey() + " is too long");
            }
            result.put(entry.getKey(), value);
        }
        if ("smtp".equals(provider)) {
            requirePort(result.get("port"));
            String encryption = result.get("encryption");
            if (encryption != null
                    && !encryption.equals("ssl")
                    && !encryption.equals("starttls")) {
                throw invalid("config.encryption must be one of ssl, starttls");
            }
        }
        return result;
    }

    private static Map<String, String> cleanSecrets(
            List<String> allowed, Map<String, String> raw) {
        Map<String, String> result = new LinkedHashMap<>();
        if (raw == null) {
            return result;
        }
        for (Map.Entry<String, String> entry : raw.entrySet()) {
            if (!allowed.contains(entry.getKey())) {
                throw invalid("unknown secret field: " + entry.getKey());
            }
            String value = text(entry.getValue());
            if (value == null) {
                continue;
            }
            if (value.length() > MAX_VALUE_LENGTH) {
                throw invalid("secrets." + entry.getKey() + " is too long");
            }
            result.put(entry.getKey(), value);
        }
        return result;
    }

    private static void requirePort(String port) {
        if (port == null) {
            return;
        }
        try {
            int value = Integer.parseInt(port);
            if (value < 1 || value > 65_535) {
                throw invalid("config.port must be between 1 and 65535");
            }
        } catch (NumberFormatException e) {
            throw invalid("config.port must be numeric");
        }
    }

    private String selectedProvider(String channel) {
        VerificationChannelSelectionEntity entity = selections.selectById(channel);
        if (entity == null || !CHANNELS.get(channel).contains(entity.getProvider())) {
            return CHANNELS.get(channel).get(0);
        }
        return entity.getProvider();
    }

    private VerificationProviderConfigEntity find(String channel, String provider) {
        return configs.selectOne(Wrappers.<VerificationProviderConfigEntity>lambdaQuery()
                .eq(VerificationProviderConfigEntity::getChannel, channel)
                .eq(VerificationProviderConfigEntity::getProvider, provider));
    }

    private static String channel(String value) {
        String channel = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        if (!CHANNELS.containsKey(channel)) {
            throw invalid("channel must be one of sms, email");
        }
        return channel;
    }

    private static String provider(String channel, String value) {
        String provider = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        if (!CHANNELS.get(channel).contains(provider)) {
            throw invalid("provider is not supported for channel " + channel);
        }
        return provider;
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}