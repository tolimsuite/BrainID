package cn.tolim.brainid.notify.sms;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("brainid.notify.sms")
public record TencentSmsNotificationProperties(
        String secretId,
        String secretKey,
        String sdkAppId,
        String signName,
        String templateId,
        @DefaultValue("ap-guangzhou") String region,
        @DefaultValue("sms.tencentcloudapi.com") String endpoint) {

    public TencentSmsNotificationProperties {
        requireNonBlank("secretId", secretId);
        requireNonBlank("secretKey", secretKey);
        requireNonBlank("sdkAppId", sdkAppId);
        requireNonBlank("signName", signName);
        requireNonBlank("templateId", templateId);
        requireNonBlank("region", region);
        requireNonBlank("endpoint", endpoint);
    }

    private static void requireNonBlank(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("brainid.notify.sms." + name + " must not be blank");
        }
    }
}