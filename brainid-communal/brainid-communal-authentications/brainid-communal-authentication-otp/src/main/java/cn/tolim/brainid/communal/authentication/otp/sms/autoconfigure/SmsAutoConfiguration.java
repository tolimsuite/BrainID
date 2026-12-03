package cn.tolim.brainid.communal.authentication.otp.sms.autoconfigure;

import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.token.RedisOtpTokenStore;
import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import cn.tolim.brainid.communal.data.cnf.service.CnfSmsProviderService;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class SmsAutoConfiguration {
    private static final Logger _logger = LoggerFactory.getLogger(SmsAutoConfiguration.class);

    @Bean(name = "smsOtpAuthnService")
    SmsOtpAuthnService smsOtpAuthnService(
            @Value("${brainid.server.persistence}") int persistence,
            CnfSmsProviderService smsProviderService,
            CnfEmailSendersService emailSendersService,
            RedisConnectionFactory redisConnFactory) {
        SmsOtpAuthnService smsOtpAuthnService =
                new SmsOtpAuthnService(smsProviderService, emailSendersService);

        if (persistence == ConstsPersistence.REDIS) {
            RedisOtpTokenStore redisOptTokenStore = new RedisOtpTokenStore(redisConnFactory);
            smsOtpAuthnService.setRedisOptTokenStore(redisOptTokenStore);
        }

        _logger.debug("SmsOtpAuthnService {} inited.", persistence == ConstsPersistence.REDIS ? "Redis" : "InMemory");
        return smsOtpAuthnService;
    }

}
