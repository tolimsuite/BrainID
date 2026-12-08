package cn.tolim.brainid.communal.job;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.communal.job.domain.ScheduledJob;
import cn.tolim.brainid.communal.job.registry.JobRegistry;
import cn.tolim.brainid.communal.job.scheduler.JobScheduler;
import cn.tolim.brainid.communal.job.support.RecordingTaskScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class JobLoggingTest {

    private static final Instant NOW = Instant.parse("2026-06-01T08:00:00Z");

    private final Logger moduleLogger = (Logger) LoggerFactory.getLogger("cn.tolim.brainid.communal.job");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    private Level previousLevel;

    @BeforeEach
    void attachAppender() {
        previousLevel = moduleLogger.getLevel();
        moduleLogger.setLevel(Level.DEBUG);
        appender.start();
        moduleLogger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        moduleLogger.detachAppender(appender);
        appender.stop();
        moduleLogger.setLevel(previousLevel);
    }

    @Test
    void emitsNoLogEventsWhileRunningJobs() {
        RecordingTaskScheduler taskScheduler = new RecordingTaskScheduler();
        JobRegistry registry = new JobRegistry();
        registry.register(new TestJob("outbox", () -> {
            throw new IllegalStateException("broker unavailable");
        }));
        registry.register(new TestJob("cleanup", () -> {
        }));
        JobScheduler scheduler = new JobScheduler(
                taskScheduler, registry, Clock.fixed(NOW, ZoneOffset.UTC), result -> {
                });

        scheduler.scheduleAll(Map.of(
                "outbox", Duration.ofSeconds(30),
                "cleanup", Duration.ofSeconds(30)));
        taskScheduler.runAll();
        scheduler.lastResult("outbox");

        assertThat(appender.list).isEmpty();
    }

    private record TestJob(String name, Runnable body) implements ScheduledJob {

        @Override
        public void run() {
            body.run();
        }
    }
}