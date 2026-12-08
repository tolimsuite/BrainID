package cn.tolim.brainid.synchronizer.feishu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.synchronizer.feishu")
public record FeishuDirectoryProperties(
        String appId,
        String appSecret,
        @DefaultValue(DEFAULT_DEPARTMENT_ID) String departmentId,
        @DefaultValue("50") int pageSize) {

    public static final String DEFAULT_DEPARTMENT_ID = "0";
    public static final int MAX_PAGE_SIZE = 50;

    public FeishuDirectoryProperties {
        requireText(appId, "appId");
        requireText(appSecret, "appSecret");
        requireText(departmentId, "departmentId");
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "pageSize must be between 1 and " + MAX_PAGE_SIZE + " but was " + pageSize);
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}