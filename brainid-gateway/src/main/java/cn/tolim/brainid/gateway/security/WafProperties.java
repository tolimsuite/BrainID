package cn.tolim.brainid.gateway.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConfigurationProperties(prefix = "brainid.waf")
public class WafProperties {

    private boolean enabled = true;

    private int maxQueryLength = 2048;

    private long maxBodyBytes = 10_485_760;

    private long maxHeaderValueLength = 8192;

    private List<String> blockedUserAgents = List.of(
            "sqlmap", "nikto", "nmap", "nuclei", "nessus", "acunetix", "w3af", "masscan");

    private List<String> extraPatterns = List.of();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getMaxQueryLength() {
        return maxQueryLength;
    }

    public void setMaxQueryLength(int maxQueryLength) {
        this.maxQueryLength = maxQueryLength;
    }

    public long getMaxBodyBytes() {
        return maxBodyBytes;
    }

    public void setMaxBodyBytes(long maxBodyBytes) {
        this.maxBodyBytes = maxBodyBytes;
    }

    public long getMaxHeaderValueLength() {
        return maxHeaderValueLength;
    }

    public void setMaxHeaderValueLength(long maxHeaderValueLength) {
        this.maxHeaderValueLength = maxHeaderValueLength;
    }

    public List<String> getBlockedUserAgents() {
        return blockedUserAgents;
    }

    public void setBlockedUserAgents(List<String> blockedUserAgents) {
        this.blockedUserAgents = blockedUserAgents;
    }

    public List<String> getExtraPatterns() {
        return extraPatterns;
    }

    public void setExtraPatterns(List<String> extraPatterns) {
        this.extraPatterns = extraPatterns;
    }
}