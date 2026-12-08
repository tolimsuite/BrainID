package cn.tolim.brainid.notify.core.config;

import java.time.Clock;
import java.time.Duration;

import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.persistence.MybatisNotificationDeliveryRepository;
import cn.tolim.brainid.notify.core.persistence.MybatisNotificationRepository;
import cn.tolim.brainid.notify.core.persistence.NotificationDeliveryMapper;
import cn.tolim.brainid.notify.core.persistence.NotificationMapper;
import cn.tolim.brainid.notify.core.repository.NotificationDeliveryRepository;
import cn.tolim.brainid.notify.core.repository.NotificationRepository;
import cn.tolim.brainid.notify.core.service.NotificationCenter;
import cn.tolim.brainid.notify.core.service.NotificationRetryService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = NotificationMapper.class)
public class NotificationCenterConfiguration {

    private static final Duration RETRY_DELAY = Duration.ofMinutes(1);

    @Bean
    public NotificationRepository notificationRepository(NotificationMapper notifications) {
        return new MybatisNotificationRepository(notifications);
    }

    @Bean
    public NotificationDeliveryRepository notificationDeliveryRepository(NotificationDeliveryMapper deliveries) {
        return new MybatisNotificationDeliveryRepository(deliveries);
    }

    @Bean
    public NotificationCenter notificationCenter(
            NotificationRepository notifications,
            NotificationDeliveryRepository deliveries,
            NotificationService notificationService) {
        return new NotificationCenter(notifications, deliveries, notificationService, Clock.systemUTC(), RETRY_DELAY);
    }

    @Bean
    public NotificationRetryService notificationRetryService(
            NotificationRepository notifications,
            NotificationDeliveryRepository deliveries,
            NotificationService notificationService) {
        return new NotificationRetryService(notifications, deliveries, notificationService, RETRY_DELAY);
    }
}