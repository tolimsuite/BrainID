package cn.tolim.brainid.mgpt.schedule;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "brainid.job.cron", name = "enable",
        havingValue = "true", matchIfMissing = false)
public class ManagementJobsConfiguration {
}
