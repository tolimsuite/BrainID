package cn.tolim.brainid.communal.lock.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "brainid.lock")
public class LockProperties {


    private String keyPrefix = "brainid:lock:";

    private long defaultWaitMs = 3000L;

    private long defaultLeaseMs = 10000L;


    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    public long getDefaultWaitMs() {
        return defaultWaitMs;
    }

    public void setDefaultWaitMs(long defaultWaitMs) {
        this.defaultWaitMs = defaultWaitMs;
    }

    public long getDefaultLeaseMs() {
        return defaultLeaseMs;
    }

    public void setDefaultLeaseMs(long defaultLeaseMs) {
        this.defaultLeaseMs = defaultLeaseMs;
    }
}
