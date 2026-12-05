package cn.tolim.brainid.mgpt.sync;

import cn.tolim.brainid.mgpt.synchronization.SynchronizationApplicationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "brainid.sync.realtime", name = "enabled",
        havingValue = "true")
public class RealtimeSynchronizationPoller {

    private final SynchronizationApplicationService synchronizationService;

    public RealtimeSynchronizationPoller(
            SynchronizationApplicationService synchronizationService) {
        this.synchronizationService = synchronizationService;
    }

    @Scheduled(fixedDelayString = "${brainid.sync.realtime.interval-ms:60000}")
    public void pollIncrementalChanges() {
        // The poller is the fallback for a lost change stream and provider webhooks, so it runs on
        // its own interval whenever realtime synchronization is enabled, not only when CDC is off.
        synchronizationService.runRealtimeIncremental();
    }
}