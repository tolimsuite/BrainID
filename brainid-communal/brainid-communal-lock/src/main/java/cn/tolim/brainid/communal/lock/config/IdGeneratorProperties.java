package cn.tolim.brainid.communal.lock.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Instant;

@ConfigurationProperties(prefix = "brainid.id")
public class IdGeneratorProperties {


    private long workerId = 0L;

    private long datacenterId = 0L;

    private Instant epoch = Instant.parse("2020-01-01T00:00:00Z");


    public long getWorkerId() {
        return workerId;
    }

    public void setWorkerId(long workerId) {
        this.workerId = workerId;
    }

    public long getDatacenterId() {
        return datacenterId;
    }

    public void setDatacenterId(long datacenterId) {
        this.datacenterId = datacenterId;
    }

    public Instant getEpoch() {
        return epoch;
    }

    public void setEpoch(Instant epoch) {
        this.epoch = epoch;
    }
}
