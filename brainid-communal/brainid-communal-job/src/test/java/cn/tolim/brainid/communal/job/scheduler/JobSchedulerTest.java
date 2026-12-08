package cn.tolim.brainid.communal.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.job.domain.JobRunResult;
import cn.tolim.brainid.communal.job.domain.JobRunStatus;
import cn.tolim.brainid.communal.job.domain.ScheduledJob;
import cn.tolim.brainid.communal.job.registry.JobRegistry;
import cn.tolim.brainid.communal.job.support.RecordingTaskScheduler;
import org.junit.jupiter.api.Test;

class JobSchedulerTest {

    private static final Instant NOW = Instant.parse("2026-06-01T08:00:00Z");
    private static final Duration DELAY = Duration.ofSeconds(30);

    private final RecordingTaskScheduler taskScheduler = new RecordingTaskScheduler();
    private final JobRegistry registry = new JobRegistry();
    private final List<JobRunResult> notified = new ArrayList<>();
    private final JobScheduler scheduler =
            new JobScheduler(taskScheduler, registry, Clock.fixed(NOW, ZoneOffset.UTC), notified::add);

    @Test
    void schedulesJobWithRequestedFixedDelayAndRecordsSuccess() {
        AtomicInteger runs = new AtomicInteger();
        registry.register(new TestJob("cleanup", runs::incrementAndGet));

        scheduler.scheduleFixedDelay("cleanup", DELAY);
        taskScheduler.runAll();

        assertThat(taskScheduler.delays()).containsExactly(DELAY);
        assertThat(runs).hasValue(1);
        JobRunResult expected = new JobRunResult("cleanup", JobRunStatus.SUCCESS, NOW, NOW, null);
        assertThat(notified).containsExactly(expected);
        assertThat(scheduler.lastResult("cleanup")).contains(expected);
    }

    @Test
    void recordsFailedRunWithSummaryAndNotifiesListener() {
        registry.register(new TestJob("outbox", () -> {
            throw new IllegalStateException("broker unavailable");
        }));

        scheduler.scheduleFixedDelay("outbox", DELAY);
        taskScheduler.runAll();

        JobRunResult result = scheduler.lastResult("outbox").orElseThrow();
        assertThat(result.status()).isEqualTo(JobRunStatus.FAILED);
        assertThat(result.startedAt()).isEqualTo(NOW);
        assertThat(result.finishedAt()).isEqualTo(NOW);
        assertThat(result.error()).isEqualTo("java.lang.IllegalStateException: broker unavailable");
        assertThat(result.error()).doesNotContain("\tat ");
        assertThat(notified).containsExactly(result);
    }

    @Test
    void recordsFailedRunWithoutListener() {
        registry.register(new TestJob("outbox", () -> {
            throw new IllegalStateException("broker unavailable");
        }));
        JobScheduler schedulerWithoutListener =
                new JobScheduler(taskScheduler, registry, Clock.fixed(NOW, ZoneOffset.UTC));

        schedulerWithoutListener.scheduleFixedDelay("outbox", DELAY);
        taskScheduler.runAll();

        assertThat(schedulerWithoutListener.lastResult("outbox").map(JobRunResult::status))
                .contains(JobRunStatus.FAILED);
    }

    @Test
    void usesExceptionTypeAsSummaryWhenMessageIsAbsent() {
        registry.register(new TestJob("outbox", () -> {
            throw new IllegalStateException();
        }));

        scheduler.scheduleFixedDelay("outbox", DELAY);
        taskScheduler.runAll();

        assertThat(scheduler.lastResult("outbox").orElseThrow().error())
                .isEqualTo("java.lang.IllegalStateException");
    }

    @Test
    void replacesLastResultOnEachRun() {
        AtomicInteger runs = new AtomicInteger();
        registry.register(new TestJob("cleanup", () -> {
            if (runs.incrementAndGet() == 1) {
                throw new IllegalStateException("temporary failure");
            }
        }));

        scheduler.scheduleFixedDelay("cleanup", DELAY);
        taskScheduler.runAll();
        assertThat(scheduler.lastResult("cleanup").map(JobRunResult::status)).contains(JobRunStatus.FAILED);

        taskScheduler.runAll();
        assertThat(scheduler.lastResult("cleanup").map(JobRunResult::status)).contains(JobRunStatus.SUCCESS);
    }

    @Test
    void lastResultIsEmptyBeforeTheFirstRun() {
        assertThat(scheduler.lastResult("cleanup")).isEmpty();
    }

    @Test
    void rejectsUnknownJobName() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> scheduler.scheduleFixedDelay("missing", DELAY))
                .withMessage("scheduled job not found: missing");
        assertThat(taskScheduler.scheduledTaskCount()).isZero();
    }

    @Test
    void rejectsNonPositiveDelay() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> scheduler.scheduleFixedDelay("cleanup", null))
                .withMessage("delay must be positive but was null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> scheduler.scheduleFixedDelay("cleanup", Duration.ZERO))
                .withMessage("delay must be positive but was PT0S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> scheduler.scheduleFixedDelay("cleanup", Duration.ofSeconds(-1)))
                .withMessage("delay must be positive but was PT-1S");
    }

    @Test
    void rejectsBlankLastResultLookupName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> scheduler.lastResult(" "))
                .withMessage("jobName must not be blank");
    }

    @Test
    void schedulesEveryJobOfTheProvidedMap() {
        registry.register(new TestJob("cleanup", () -> {
        }));
        registry.register(new TestJob("outbox", () -> {
        }));

        scheduler.scheduleAll(Map.of("cleanup", Duration.ofSeconds(5), "outbox", Duration.ofSeconds(60)));

        assertThat(taskScheduler.delays()).containsExactlyInAnyOrder(Duration.ofSeconds(5), Duration.ofSeconds(60));
        taskScheduler.runAll();
        assertThat(scheduler.lastResult("cleanup")).isPresent();
        assertThat(scheduler.lastResult("outbox")).isPresent();
    }

    private record TestJob(String name, Runnable body) implements ScheduledJob {

        @Override
        public void run() {
            body.run();
        }
    }
}