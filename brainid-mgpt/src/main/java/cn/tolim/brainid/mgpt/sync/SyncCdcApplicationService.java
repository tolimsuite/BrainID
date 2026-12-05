package cn.tolim.brainid.mgpt.sync;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SyncCdcApplicationService {

    private final SyncCdcMetrics metrics;

    private final boolean enabled;

    public SyncCdcApplicationService(
            SyncCdcMetrics metrics,
            @Value("${brainid.sync.cdc.enabled:true}") boolean enabled) {
        this.metrics = metrics;
        this.enabled = enabled;
    }

    public CdcStatus status() {
        return new CdcStatus(enabled, metrics.received(), metrics.batches(),
                metrics.pushes(), metrics.failures(), metrics.disconnects(), metrics.lastEventAt());
    }
}