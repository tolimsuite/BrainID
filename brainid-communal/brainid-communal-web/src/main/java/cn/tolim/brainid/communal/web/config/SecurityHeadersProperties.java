package cn.tolim.brainid.communal.web.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "brainid.web.security-headers")
public class SecurityHeadersProperties {

    private String frameOptions = "DENY";

    private String contentSecurityPolicy = "default-src 'self'; frame-ancestors 'none'";

    public String getFrameOptions() {
        return frameOptions;
    }

    public void setFrameOptions(String frameOptions) {
        this.frameOptions = frameOptions;
    }

    public String getContentSecurityPolicy() {
        return contentSecurityPolicy;
    }

    public void setContentSecurityPolicy(String contentSecurityPolicy) {
        this.contentSecurityPolicy = contentSecurityPolicy;
    }
}