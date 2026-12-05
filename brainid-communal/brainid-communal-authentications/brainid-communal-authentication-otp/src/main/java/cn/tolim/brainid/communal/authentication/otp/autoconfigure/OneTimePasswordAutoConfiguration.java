package cn.tolim.brainid.communal.authentication.otp.autoconfigure;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.MailOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.algorithm.OtpKeyUriFormat;
import cn.tolim.brainid.communal.authentication.otp.impl.CapOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.impl.HotpOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.impl.MailOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.impl.RsaOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.impl.TimeBasedOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.InMemoryOtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.RedisOtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.token.RedisOtpTokenStore;
import cn.tolim.brainid.communal.core.config.EmailConfig;
import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.stream.Collectors;

@AutoConfiguration
public class OneTimePasswordAutoConfiguration {
    private static final Logger _logger = LoggerFactory.getLogger(OneTimePasswordAutoConfiguration.class);

    @Bean
    OtpKeyUriFormat otpKeyUriFormat(
            @Value("${brainid.otp.policy.type:totp}")
            String type,
            @Value("${brainid.otp.policy.domain:tolim.cn}")
            String domain,
            @Value("${brainid.otp.policy.issuer:BrainID}")
            String issuer,
            @Value("${brainid.otp.policy.digits:6}")
            int digits,
            @Value("${brainid.otp.policy.period:30}")
            int period) {

        OtpKeyUriFormat otpKeyUriFormat = new OtpKeyUriFormat(type, issuer, domain, digits, period);
        _logger.debug("OTP KeyUri Format {}", otpKeyUriFormat);
        return otpKeyUriFormat;
    }

    @Bean(name = "mailOtpAuthnService")
    MailOtpAuthnService mailOtpAuthnService(
            @Value("${brainid.server.persistence:0}") int persistence,
            CnfEmailSendersService emailSendersService,
            RedisConnectionFactory redisConnFactory) {
        MailOtpAuthnService otpAuthnService =
                new MailOtpAuthnService(emailSendersService);

        if (persistence == ConstsPersistence.REDIS) {
            RedisOtpTokenStore redisOptTokenStore = new RedisOtpTokenStore(redisConnFactory);
            otpAuthnService.setRedisOptTokenStore(redisOptTokenStore);
        }

        _logger.debug("MailOtpAuthnService {} inited.",
                persistence == ConstsPersistence.REDIS ? "Redis" : "InMemory");
        return otpAuthnService;
    }

    @Bean
    OtpRateLimiter otpRateLimiter(
            @Value("${brainid.server.persistence:0}") int persistence,
            RedisConnectionFactory redisConnFactory) {
        if (persistence == ConstsPersistence.REDIS) {
            _logger.debug("OtpRateLimiter inited with Redis.");
            return new RedisOtpRateLimiter(redisConnFactory);
        }
        _logger.debug("OtpRateLimiter inited with in-process counters.");
        return new InMemoryOtpRateLimiter();
    }

    @Bean
    TimeBasedOtpAuthn timeBasedOtpAuthn(
            @Value("${brainid.otp.policy.digits:6}")
            int digits,
            @Value("${brainid.otp.policy.period:30}")
            int period) {
        TimeBasedOtpAuthn timeBasedOtpAuthn = new TimeBasedOtpAuthn(digits, period);
        _logger.debug("TimeBasedOtpAuthn inited.");
        return timeBasedOtpAuthn;
    }

    @Bean
    HotpOtpAuthn hotpOtpAuthn(
            @Value("${brainid.otp.policy.digits:6}")
            int digits) {
        HotpOtpAuthn hotpOtpAuthn = new HotpOtpAuthn();
        hotpOtpAuthn.setDigits(digits);
        _logger.debug("HotpOtpAuthn inited.");
        return hotpOtpAuthn;
    }

    @Bean
    RsaOtpAuthn rsaOtpAuthn() {
        _logger.debug("RsaOtpAuthn inited.");
        return new RsaOtpAuthn();
    }

    @Bean
    CapOtpAuthn capOtpAuthn() {
        _logger.debug("CapOtpAuthn inited.");
        return new CapOtpAuthn();
    }

    @Bean
    AbstractOtpAuthn tfaOtpAuthn(
            @Value("${brainid.login.mfa.type:TimeBasedOtpAuthn}") String mfaType,
            @Value("${brainid.otp.policy.digits:6}")
            int digits,
            @Value("${brainid.otp.policy.period:30}")
            int period,
            @Value("${brainid.server.persistence:0}") int persistence,
            RedisConnectionFactory redisConnFactory) {
        AbstractOtpAuthn tfaOtpAuthn = new TimeBasedOtpAuthn(digits, period);
        _logger.debug("TFAOtpAuthn inited.");

        if (persistence == ConstsPersistence.REDIS) {
            RedisOtpTokenStore redisOptTokenStore = new RedisOtpTokenStore(redisConnFactory);
            tfaOtpAuthn.setOptTokenStore(redisOptTokenStore);
        }

        tfaOtpAuthn.initPropertys();
        return tfaOtpAuthn;
    }

    @Bean
    MailOtpAuthn mailOtpAuthn(
            EmailConfig emailConfig,
            @Value("${spring.mail.properties.mailotp.message.subject:One Time PassWord}")
            String messageSubject,
            @Value("${spring.mail.properties.mailotp.message.template:You Token is %s }")
            String messageTemplate,
            @Value("${spring.mail.properties.mailotp.message.validity:300}")
            int messageValidity,
            @Value("${spring.mail.properties.mailotp.message.type:text}")
            String messageType
    ) {
        if (messageType != null && "html".equalsIgnoreCase(messageType)) {
            Resource resource = new ClassPathResource("messages/email/forgotpassword.html");
            try {
                BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(resource.getInputStream()));
                messageTemplate = bufferedReader.lines().collect(Collectors.joining("\n"));
                bufferedReader.close();
            } catch (IOException e) {
                _logger.error("mailOtpAuthn IOException ", e);
            }
        }
        _logger.trace("messageTemplate \n {}", messageTemplate);
        MailOtpAuthn mailOtpAuthn = new MailOtpAuthn();
        mailOtpAuthn.setSubject(messageSubject);
        mailOtpAuthn.setMessageTemplate(messageTemplate);
        mailOtpAuthn.setEmailConfig(emailConfig);
        mailOtpAuthn.setInterval(messageValidity);
        _logger.debug("MailOtpAuthn inited.");
        return mailOtpAuthn;
    }

}
