package cn.tolim.brainid.mgpt.sync;

import cn.tolim.brainid.communal.core.error.ValidationException;

import java.util.Locale;

enum SyncWebhookProvider {

    DINGTALK("dingtalk"),

    FEISHU("feishu"),

    WORKWEIXIN("workweixin"),

    LDAP("ldap"),

    JDBC("jdbc");

    private static final String SERVICE_SUFFIX = "SynchronizerService";

    private final String servicePrefix;

    SyncWebhookProvider(String servicePrefix) {
        this.servicePrefix = servicePrefix;
    }

    static SyncWebhookProvider parse(String provider) {
        String candidate = provider.trim().toLowerCase(Locale.ROOT);
        for (SyncWebhookProvider value : values()) {
            if (value.servicePrefix.equals(candidate)) {
                return value;
            }
        }
        throw new ValidationException("SYNC_WEBHOOK_PROVIDER_INVALID",
                "Unsupported synchronization provider: " + provider);
    }

    boolean matches(String service) {
        return service != null
                && service.trim().equalsIgnoreCase(servicePrefix + SERVICE_SUFFIX);
    }
}