package cn.tolim.brainid.mgt.log.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;

public enum AuditLogCategory {

    LOGIN(Set.of(
            "LOGIN_SUCCEEDED",
            "LOGIN_FAILED")),
    APPLICATION(Set.of(
            "AUTHORIZATION_REVOKED",
            "APPLICATION_CREATED",
            "APPLICATION_UPDATED",
            "APPLICATION_STATUS_UPDATED",
            "APPLICATION_DELETED",
            "APPLICATION_CACHE_CLEARED",
            "APPLICATION_ACCESS_UPDATED",
            "APPLICATION_LINKS_UPDATED")),
    SECURITY(Set.of(
            "LOGIN_FAILED",
            "ACCOUNT_DISABLED",
            "PERMISSION_CHANGED",
            "IDENTITY_LINKED",
            "PASSWORD_RESET_SUCCEEDED",
            "PASSWORD_RESET_FAILED",
            "TOKEN_REVOKED",
            "USER_PASSWORD_RESET",
            "USER_SESSIONS_LOGGED_OUT",
            "USER_ALL_SESSIONS_LOGGED_OUT",
            "ORGANIZATION_SESSIONS_LOGGED_OUT",
            "USER_GROUP_SESSIONS_LOGGED_OUT",
            "USER_PURGED")),
    SYSTEM(Set.of(
            "ORGANIZATION_CREATED",
            "ORGANIZATION_UPDATED",
            "ORGANIZATION_DELETED",
            "ORGANIZATION_BATCH_DELETED",
            "ORGANIZATION_REORDERED",
            "USER_CREATED",
            "USER_PROFILE_UPDATED",
            "USER_DELETED",
            "USER_RESTORED",
            "USER_GROUP_CREATED",
            "USER_GROUP_UPDATED",
            "USER_GROUP_DELETED",
            "USER_GROUP_REORDERED",
            "PLATFORM_INTEGRATION_UPDATED",
            "PLATFORM_INTEGRATION_TESTED",
            "PLATFORM_LOGIN_SETTINGS_UPDATED",
            "OPEN_APP_SETTINGS_UPDATED",
            "VERIFICATION_SECURITY_UPDATED",
            "VERIFICATION_CHANNEL_UPDATED",
            "VERIFICATION_PROVIDER_UPDATED",
            "VERIFICATION_PROVIDER_TESTED",
            "VERIFICATION_RECORDS_DELETED",
            "VERIFICATION_TEMPLATE_UPDATED",
            "SYNC_INBOUND_SETTINGS_UPDATED",
            "SYNC_OUTBOUND_SETTINGS_UPDATED",
            "SYSTEM_PARAMETERS_UPDATED")),
    PROTOCOL(Set.of(
            "TOKEN_ISSUED",
            "TOKEN_REVOKED",
            "TOKEN_INTROSPECTED",
            "TOKEN_REQUEST_REJECTED",
            "CLIENT_AUTHENTICATION_REJECTED",
            "SESSION_LOGGED_OUT",
            "SESSION_LOGOUT_REJECTED"));

    private final Set<String> eventCodes;

    AuditLogCategory(Set<String> eventCodes) {
        this.eventCodes = eventCodes;
    }

    public List<String> eventCodes() {
        return List.copyOf(eventCodes);
    }

    public static AuditLogCategory of(String value) {
        if (value == null || value.isBlank()) {
            throw invalid("category is required");
        }
        try {
            return valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw invalid("category must be one of login, application, security, system, protocol");
        }
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}