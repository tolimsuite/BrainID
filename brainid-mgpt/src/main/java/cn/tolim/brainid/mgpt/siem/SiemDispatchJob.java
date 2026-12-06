package cn.tolim.brainid.mgpt.siem;

import cn.tolim.brainid.communal.data.siem.SiemDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "brainid.siem", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class SiemDispatchJob {

    private static final Logger LOGGER = LoggerFactory.getLogger(SiemDispatchJob.class);

    private final SiemDispatcher dispatcher;

    public SiemDispatchJob(SiemDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${brainid.siem.dispatch-interval-ms:30000}")
    public void dispatchPendingEvents() {
        int sent = dispatcher.dispatch();
        if (sent > 0) {
            LOGGER.info("SIEM dispatcher sent {} events", sent);
        }
    }
}