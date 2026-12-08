package cn.tolim.brainid.communal.job.config;

import java.time.Clock;
import java.util.List;

import cn.tolim.brainid.communal.job.domain.ScheduledJob;
import cn.tolim.brainid.communal.job.registry.JobRegistry;
import cn.tolim.brainid.communal.job.scheduler.JobExecutionListener;
import cn.tolim.brainid.communal.job.scheduler.JobScheduler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration(proxyBeanMethods = false)
public class JobConfiguration {

    @Bean
    @ConditionalOnMissingBean(TaskScheduler.class)
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("brainid-job-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        return scheduler;
    }

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public JobRegistry jobRegistry(List<ScheduledJob> jobs) {
        JobRegistry registry = new JobRegistry();
        jobs.forEach(registry::register);
        return registry;
    }

    @Bean
    public JobScheduler jobScheduler(
            TaskScheduler taskScheduler,
            JobRegistry registry,
            Clock clock,
            ObjectProvider<JobExecutionListener> listener) {
        return new JobScheduler(taskScheduler, registry, clock, listener.getIfAvailable());
    }
}