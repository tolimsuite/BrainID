package cn.tolim.brainid.mgpt.event;

import cn.tolim.brainid.communal.data.event.Deliveries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "brainid.webhook", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class WebhookDispatcher {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookDispatcher.class);

    private final Deliveries deliveries;

    public WebhookDispatcher(Deliveries deliveries) {
        this.deliveries = deliveries;
    }

    @Scheduled(fixedDelayString = "${brainid.webhook.dispatch-interval-ms:5000}")
    public void dispatchDueDeliveries() {
        int processed = deliveries.dispatchDue();
        if (processed > 0) {
            LOGGER.info("Webhook dispatcher processed {} deliveries", processed);
        }
    }
}