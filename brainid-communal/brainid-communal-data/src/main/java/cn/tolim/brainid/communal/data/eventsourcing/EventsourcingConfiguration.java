package cn.tolim.brainid.communal.data.eventsourcing;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class EventsourcingConfiguration {

    @Bean
    SnapshotPolicy snapshotPolicy() {
        return SnapshotPolicy.defaults();
    }
}