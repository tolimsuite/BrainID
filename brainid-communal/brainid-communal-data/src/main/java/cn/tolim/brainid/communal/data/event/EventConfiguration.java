package cn.tolim.brainid.communal.data.event;

import cn.tolim.brainid.communal.data.audit.mask.SensitiveDataMasker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

@Configuration(proxyBeanMethods = false)
public class EventConfiguration {

    @Bean
    UrlGuard webhookUrlGuard(@Value("${brainid.webhook.allow-private:false}") boolean allowPrivate) {
        return new UrlGuard(EventConfiguration::resolveHost, allowPrivate);
    }

    @Bean
    WebhookSender webhookSender() {
        return new WebhookSender();
    }

    @Bean
    SensitiveDataMasker sensitiveDataMasker(
            @Value("${brainid.event.audit.mask-patterns:}") String[] extraPatterns) {
        return new SensitiveDataMasker(Arrays.asList(extraPatterns));
    }

    @Bean(destroyMethod = "close")
    AuditEventDispatcher auditEventDispatcher(
            AuditEventPublisher publisher,
            @Value("${brainid.event.audit.workers:1}") int workers,
            @Value("${brainid.event.audit.queue-capacity:1000}") int queueCapacity) {
        return new AuditEventDispatcher(publisher, workers, queueCapacity);
    }

    private static List<InetAddress> resolveHost(String host) throws UnknownHostException {
        return Arrays.asList(InetAddress.getAllByName(host));
    }
}