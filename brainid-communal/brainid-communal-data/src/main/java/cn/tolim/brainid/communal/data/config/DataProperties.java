package cn.tolim.brainid.communal.data.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "brainid.data")
public record DataProperties(long nodeId, boolean sqlLogging) {

    public static final long MIN_NODE_ID = 0;
    public static final long MAX_NODE_ID = 1023;

    public DataProperties {
        if (nodeId < MIN_NODE_ID || nodeId > MAX_NODE_ID) {
            throw new IllegalArgumentException(
                    "brainid.data.nodeId must be between " + MIN_NODE_ID + " and " + MAX_NODE_ID + ": " + nodeId);
        }
    }
}