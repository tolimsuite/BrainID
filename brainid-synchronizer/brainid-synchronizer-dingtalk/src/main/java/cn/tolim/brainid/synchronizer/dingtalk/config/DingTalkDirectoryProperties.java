package cn.tolim.brainid.synchronizer.dingtalk.config;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.synchronizer.dingtalk")
public record DingTalkDirectoryProperties(
        String appKey,
        String appSecret,
        @DefaultValue(DEFAULT_ROOT_DEPARTMENT_ID) long rootDepartmentId,
        @DefaultValue("100") int pageSize,
        @DefaultValue(DEFAULT_BASE_URL) String baseUrl,
        @DefaultValue(DEFAULT_LANGUAGE) String language,
        @DefaultValue("300") long tokenSafetyMarginSeconds) {

    public static final String DEFAULT_ROOT_DEPARTMENT_ID = "1";
    public static final String DEFAULT_BASE_URL = "https://oapi.dingtalk.com";
    public static final String DEFAULT_LANGUAGE = "zh_CN";
    public static final int MAX_PAGE_SIZE = 100;

    public DingTalkDirectoryProperties {
        requireText(appKey, "appKey");
        requireText(appSecret, "appSecret");
        if (rootDepartmentId < 1) {
            throw new IllegalArgumentException(
                    "rootDepartmentId must be positive but was " + rootDepartmentId);
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "pageSize must be between 1 and " + MAX_PAGE_SIZE + " but was " + pageSize);
        }
        baseUrl = normalizeBaseUrl(baseUrl);
        requireText(language, "language");
        if (tokenSafetyMarginSeconds < 0) {
            throw new IllegalArgumentException("tokenSafetyMarginSeconds must not be negative but was "
                    + tokenSafetyMarginSeconds);
        }
    }

    @Override
    public String toString() {
        return "DingTalkDirectoryProperties[appKey=" + appKey
                + ", appSecret=***"
                + ", rootDepartmentId=" + rootDepartmentId
                + ", pageSize=" + pageSize
                + ", baseUrl=" + baseUrl
                + ", language=" + language
                + ", tokenSafetyMarginSeconds=" + tokenSafetyMarginSeconds + "]";
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private static String normalizeBaseUrl(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("baseUrl must not be blank");
        }
        String normalized = value.strip();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        URI uri;
        try {
            uri = URI.create(normalized);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "baseUrl must be an absolute http or https URL but was " + value, e);
        }
        boolean http = "http".equals(uri.getScheme()) || "https".equals(uri.getScheme());
        if (!http || uri.getHost() == null || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException(
                    "baseUrl must be an absolute http or https URL but was " + value);
        }
        return normalized;
    }
}