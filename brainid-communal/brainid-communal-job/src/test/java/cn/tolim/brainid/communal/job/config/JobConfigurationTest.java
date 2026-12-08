package cn.tolim.brainid.communal.job.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import cn.tolim.brainid.communal.job.domain.JobRunResult;
import cn.tolim.brainid.communal.job.domain.ScheduledJob;
import cn.tolim.brainid.communal.job.registry.JobRegistry;
import cn.tolim.brainid.communal.job.scheduler.JobExecutionListener;
import cn.tolim.brainid.communal.job.scheduler.JobScheduler;
import cn.tolim.brainid.communal.job.support.RecordingTaskScheduler;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

class JobConfigurationTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(JobConfiguration.class);

    @Test
    void exposesNamedThreadPoolSchedulerWithSmallPool() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(TaskScheduler.class);
            ThreadPoolTaskScheduler scheduler = context.getBean(ThreadPoolTaskScheduler.class);
            assertThat(scheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(2);
            assertThat(scheduler.getThreadNamePrefix()).isEqualTo("brainid-job-");
            assertThat(scheduler.getPoolSize()).isZero();
        });
    }

    @Test
    void backsOffWhenTaskSchedulerBeanAlreadyExists() {
        RecordingTaskScheduler existing = new RecordingTaskScheduler();

        runner.withBean(TaskScheduler.class, () -> existing).run(context -> {
            assertThat(context).hasSingleBean(TaskScheduler.class);
            assertThat(context.getBean(TaskScheduler.class)).isSameAs(existing);
        });
    }

    @Test
    void exposesUtcClock() {
        runner.run(context ->
                assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC));
    }

    @Test
    void registersScheduledJobBeansInTheRegistry() {
        ScheduledJob cleanup = new TestJob("cleanup");

        runner.withBean(ScheduledJob.class, () -> cleanup).run(context -> {
            JobRegistry registry = context.getBean(JobRegistry.class);

            assertThat(registry.jobs()).containsExactly(cleanup);
        });
    }

    @Test
    void wiresSchedulerWithRegisteredJobsAndOptionalListener() {
        RecordingTaskScheduler taskScheduler = new RecordingTaskScheduler();
        List<JobRunResult> notified = new ArrayList<>();

        runner.withBean(TaskScheduler.class, () -> taskScheduler)
                .withBean(ScheduledJob.class, () -> new TestJob("cleanup"))
                .withBean(JobExecutionListener.class, () -> notified::add)
                .run(context -> {
                    assertThat(context).hasSingleBean(JobScheduler.class);
                    JobScheduler scheduler = context.getBean(JobScheduler.class);

                    scheduler.scheduleFixedDelay("cleanup", Duration.ofSeconds(1));
                    taskScheduler.runAll();

                    assertThat(notified).singleElement()
                            .extracting(JobRunResult::jobName)
                            .isEqualTo("cleanup");
                });
    }

    private record TestJob(String name) implements ScheduledJob {

        @Override
        public void run() {
        }
    }
}