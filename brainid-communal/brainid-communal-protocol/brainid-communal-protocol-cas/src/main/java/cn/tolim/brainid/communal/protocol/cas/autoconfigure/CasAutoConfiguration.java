package cn.tolim.brainid.communal.protocol.cas.autoconfigure;

import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import cn.tolim.brainid.communal.protocol.cas.ticket.TicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.pgt.InMemoryProxyGrantingTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.pgt.RedisProxyGrantingTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.st.InMemoryTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.st.RedisTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.tgt.InMemoryTicketGrantingTicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.tgt.RedisTicketGrantingTicketServices;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

@AutoConfiguration
@ComponentScan(basePackages = {
        "cn.tolim.brainid.communal.protocol.cas.endpoint"
})
public class CasAutoConfiguration implements InitializingBean {
    private static final Logger _logger = LoggerFactory.getLogger(CasAutoConfiguration.class);

    @Bean(name = "casTicketServices")
    TicketServices casTicketServices(
            @Value("${brainid.server.persistence}") int persistence,
            RedisConnectionFactory redisConnFactory) {
        _logger.debug("init casTicketServices.");
        TicketServices casTicketServices = null;
        if (persistence == ConstsPersistence.REDIS) {
            casTicketServices = new RedisTicketServices(redisConnFactory);
            _logger.debug("RedisTicketServices");
        } else {
            casTicketServices = new InMemoryTicketServices();
            _logger.debug("InMemoryTicketServices");
        }
        return casTicketServices;
    }

    @Bean(name = "casTicketGrantingTicketServices")
    TicketServices casTicketGrantingTicketServices(
            @Value("${brainid.server.persistence}") int persistence,
            RedisConnectionFactory redisConnFactory) {
        _logger.debug("init casTicketGrantingTicketServices.");
        TicketServices casTicketServices = null;
        if (persistence == ConstsPersistence.REDIS) {
            casTicketServices = new RedisTicketGrantingTicketServices(redisConnFactory);
            _logger.debug("RedisTicketGrantingTicketServices");
        } else {
            casTicketServices = new InMemoryTicketGrantingTicketServices();
            _logger.debug("InMemoryTicketGrantingTicketServices");
        }
        return casTicketServices;
    }

    @Bean(name = "casProxyGrantingTicketServices")
    TicketServices casProxyGrantingTicketServices(
            @Value("${brainid.server.persistence}") int persistence,
            RedisConnectionFactory redisConnFactory) {
        _logger.debug("init casTicketGrantingTicketServices.");
        TicketServices casTicketServices = null;
        if (persistence == ConstsPersistence.REDIS) {
            casTicketServices = new RedisProxyGrantingTicketServices(redisConnFactory);
            _logger.debug("RedisProxyGrantingTicketServices");
        } else {
            casTicketServices = new InMemoryProxyGrantingTicketServices();
            _logger.debug("InMemoryProxyGrantingTicketServices");
        }
        return casTicketServices;
    }

    @Override
    public void afterPropertiesSet() throws Exception {

    }
}
