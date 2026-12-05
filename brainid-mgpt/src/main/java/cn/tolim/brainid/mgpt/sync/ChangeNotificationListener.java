package cn.tolim.brainid.mgpt.sync;

import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.syncclient.ScimClientService;
import cn.tolim.brainid.communal.data.syncclient.ScimConnection;
import cn.tolim.brainid.communal.data.syncclient.ScimConnectionRepository;
import cn.tolim.brainid.communal.data.syncclient.ScimResourceType;
import cn.tolim.brainid.communal.data.syncclient.ScimRunResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
@ConditionalOnProperty(prefix = "brainid.sync.cdc", name = "enabled",
        havingValue = "true", matchIfMissing = true)
public class ChangeNotificationListener {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ChangeNotificationListener.class);

    private static final int MAX_POLL_TIMEOUT_MILLIS = 1000;

    private final DataSource dataSource;
    private final PolicyEngine policyEngine;
    private final ScimClientService scimClientService;
    private final ScimConnectionRepository connectionRepository;
    private final PasswordReciprocal passwordReciprocal;
    private final SyncCdcMetrics metrics;
    private final ChangeBatchAccumulator accumulator;
    private final ExecutorService listener;
    private final Clock clock;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private volatile boolean running = true;

    public ChangeNotificationListener(
            DataSource dataSource,
            PolicyEngine policyEngine,
            ScimClientService scimClientService,
            ScimConnectionRepository connectionRepository,
            PasswordReciprocal passwordReciprocal,
            SyncCdcMetrics metrics,
            Clock clock,
            @Value("${brainid.sync.cdc.debounce-ms:500}") long debounceMillis) {
        this.dataSource = dataSource;
        this.policyEngine = policyEngine;
        this.scimClientService = scimClientService;
        this.connectionRepository = connectionRepository;
        this.passwordReciprocal = passwordReciprocal;
        this.metrics = metrics;
        this.clock = clock;
        this.accumulator = new ChangeBatchAccumulator(Duration.ofMillis(debounceMillis));
        this.listener = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "brainid-sync-cdc");
            thread.setDaemon(true);
            return thread;
        });
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        listener.execute(this::listen);
    }

    @PreDestroy
    public void stop() {
        running = false;
        listener.shutdownNow();
    }

    private void listen() {
        int failures = 0;
        while (running) {
            try (PgChangeChannel channel = PgChangeChannel.open(dataSource)) {
                failures = 0;
                while (running) {
                    flushBatch();
                    for (String payload : channel.poll(pollTimeoutMillis())) {
                        onNotification(payload);
                    }
                }
            } catch (SQLException | RuntimeException exception) {
                failures++;
                metrics.listenerDisconnected();
                if (!CdcReconnect.shouldRetry(running, failures)) {
                    return;
                }
                long delayMillis = CdcReconnect.delayMillis(failures);
                // The channel is reopened with exponential backoff so a database restart heals.
                LOGGER.error("Change data capture listener lost its channel, channel={},"
                        + " attempt={}, retryInMs={}", PgChangeChannel.CHANNEL, failures,
                        delayMillis, exception);
                if (!pause(delayMillis)) {
                    return;
                }
            }
        }
    }

    private boolean pause(long delayMillis) {
        try {
            Thread.sleep(delayMillis);
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void onNotification(String payload) {
        metrics.notificationReceived(clock.instant());
        ChangeNotification notification;
        try {
            notification = ChangeNotification.parse(objectMapper, payload);
        } catch (IllegalArgumentException exception) {
            metrics.failureRecorded();
            LOGGER.error("Unreadable change notification was discarded, payload={}",
                    payload, exception);
            return;
        }
        accumulator.add(notification, System.nanoTime());
    }

    private void flushBatch() {
        List<ChangeNotification> batch = accumulator.drainIfDue(System.nanoTime());
        if (batch.isEmpty()) {
            return;
        }
        metrics.batchProcessed();
        invalidatePolicies(batch);
        pushScimChanges(batch);
    }

    private void invalidatePolicies(List<ChangeNotification> batch) {
        for (ChangeNotification notification : batch) {
            if (SyncChangeTables.affectsPolicy(notification.table())) {
                policyEngine.invalidate(notification.instId());
            }
        }
    }

    private void pushScimChanges(List<ChangeNotification> batch) {
        for (Map.Entry<String, Set<ScimResourceType>> plan : plans(batch).entrySet()) {
            try {
                push(plan.getKey(), plan.getValue());
            } catch (RuntimeException exception) {
                // one failing institution must not stop the pushes planned for the next institution
                metrics.failureRecorded();
                LOGGER.error("SCIM push after a change notification failed, instId={}, resources={}",
                        plan.getKey(), plan.getValue(), exception);
            }
        }
    }

    private void push(String instId, Set<ScimResourceType> resources) {
        for (ScimConnection connection : connectionRepository.findEnabled(instId)) {
            for (ScimResourceType resource : resources) {
                ScimRunResult result = scimClientService.run(reveal(connection), resource).getFirst();
                metrics.pushCompleted();
                LOGGER.info("SCIM push after a change notification, connectionId={}, resource={},"
                                + " status={}, created={}, updated={}, failed={}",
                        connection.id(), resource, result.status(), result.created(),
                        result.updated(), result.failed());
            }
        }
    }

    private static Map<String, Set<ScimResourceType>> plans(List<ChangeNotification> batch) {
        Map<String, Set<ScimResourceType>> plans = new LinkedHashMap<>();
        for (ChangeNotification notification : batch) {
            Set<ScimResourceType> resources =
                    SyncChangeTables.scimResources(notification.table());
            if (resources.isEmpty()) {
                continue;
            }
            plans.computeIfAbsent(notification.instId(),
                            ignored -> EnumSet.noneOf(ScimResourceType.class))
                    .addAll(resources);
        }
        return plans;
    }

    private int pollTimeoutMillis() {
        long untilDue = accumulator.millisUntilDue(System.nanoTime());
        if (untilDue == Long.MAX_VALUE) {
            return MAX_POLL_TIMEOUT_MILLIS;
        }
        return (int) Math.max(1L, Math.min(MAX_POLL_TIMEOUT_MILLIS, untilDue));
    }

    private ScimConnection reveal(ScimConnection connection) {
        return new ScimConnection(
                connection.id(),
                connection.instId(),
                connection.name(),
                connection.endpoint(),
                connection.authMode(),
                decode(connection.token()),
                connection.username(),
                decode(connection.password()),
                connection.enabled(),
                connection.lastRun(),
                connection.status(),
                connection.createdBy(),
                connection.createdDate());
    }

    // stored SCIM credentials are reciprocal-encrypted and the HTTP client signs with plaintext
    private String decode(String secret) {
        return StringUtils.isBlank(secret) ? null : passwordReciprocal.decoder(secret);
    }
}