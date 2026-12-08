package cn.tolim.brainid.communal.job.scheduler;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

import cn.tolim.brainid.communal.job.domain.JobRunResult;
import cn.tolim.brainid.communal.job.domain.JobRunStatus;
import cn.tolim.brainid.communal.job.domain.ScheduledJob;
import cn.tolim.brainid.communal.job.registry.JobRegistry;
import org.springframework.scheduling.TaskScheduler;

public final class JobScheduler {

    private final TaskScheduler taskScheduler;
    private final JobRegistry registry;
    private final Clock clock;
    private final JobExecutionListener listener;
    // run history is in-memory only; durable scheduling belongs to the service runtime
    private final Map<String, JobRunResult> lastResults = new ConcurrentHashMap<>();

    public JobScheduler(TaskScheduler taskScheduler, JobRegistry registry, Clock clock) {
        this(taskScheduler, registry, clock, null);
    }

    public JobScheduler(
            TaskScheduler taskScheduler, JobRegistry registry, Clock clock, JobExecutionListener listener) {
        this.taskScheduler = taskScheduler;
        this.registry = registry;
        this.clock = clock;
        this.listener = listener;
    }

    public ScheduledFuture<?> scheduleFixedDelay(String jobName, Duration delay) {
        if (delay == null || delay.isNegative() || delay.isZero()) {
            throw new IllegalArgumentException("delay must be positive but was " + delay);
        }
        ScheduledJob job = registry.require(jobName);
        return taskScheduler.scheduleWithFixedDelay(() -> execute(job), delay);
    }

    public void scheduleAll(Map<String, Duration> delays) {
        delays.forEach(this::scheduleFixedDelay);
    }

    public Optional<JobRunResult> lastResult(String jobName) {
        if (jobName == null || jobName.isBlank()) {
            throw new IllegalArgumentException("jobName must not be blank");
        }
        return Optional.ofNullable(lastResults.get(jobName));
    }

    // outcomes are recorded and handed to the listener; this class keeps job data out of logs
    private void execute(ScheduledJob job) {
        Instant startedAt = clock.instant();
        try {
            job.run();
            record(new JobRunResult(job.name(), JobRunStatus.SUCCESS, startedAt, clock.instant(), null));
        } catch (RuntimeException exception) {
            record(new JobRunResult(
                    job.name(), JobRunStatus.FAILED, startedAt, clock.instant(), summarize(exception)));
        }
    }

    private void record(JobRunResult result) {
        lastResults.put(result.jobName(), result);
        if (listener != null) {
            listener.onRun(result);
        }
    }

    private static String summarize(RuntimeException exception) {
        String message = exception.getMessage();
        String type = exception.getClass().getName();
        return message == null || message.isBlank() ? type : type + ": " + message;
    }
}