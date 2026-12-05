package cn.tolim.brainid.mgpt.sync;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration(proxyBeanMethods = false)
public class SyncWebhookConfiguration {

    @Bean(name = "syncWebhookExecutor", destroyMethod = "shutdownNow")
    ExecutorService syncWebhookExecutor() {
        return Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "brainid-sync-webhook");
            thread.setDaemon(true);
            return thread;
        });
    }
}