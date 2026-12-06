package cn.tolim.brainid.sso.radius;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
public class RadiusStatusService {

    private final boolean enabled;
    private final int port;
    private final AtomicLong requests = new AtomicLong();
    private final AtomicLong accepted = new AtomicLong();
    private final AtomicLong rejected = new AtomicLong();
    private final AtomicLong malformed = new AtomicLong();

    public RadiusStatusService(
            @Value("${brainid.radius.enabled:false}") boolean enabled,
            @Value("${brainid.radius.port:1812}") int port) {
        this.enabled = enabled;
        this.port = port;
    }

    public RadiusStatus status() {
        return new RadiusStatus(enabled, port, requests.get(), accepted.get(),
                rejected.get(), malformed.get());
    }

    void recordRequest() {
        requests.incrementAndGet();
    }

    void recordAccepted() {
        accepted.incrementAndGet();
    }

    void recordRejected() {
        rejected.incrementAndGet();
    }

    void recordMalformed() {
        malformed.incrementAndGet();
    }
}