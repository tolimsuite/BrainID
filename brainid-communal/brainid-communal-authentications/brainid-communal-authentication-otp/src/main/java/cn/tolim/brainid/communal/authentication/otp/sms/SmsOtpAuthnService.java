package cn.tolim.brainid.communal.authentication.otp.sms;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.impl.MailOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.token.RedisOtpTokenStore;
import cn.tolim.brainid.communal.core.config.EmailConfig;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.cnf.entity.CnfEmailSenders;
import cn.tolim.brainid.communal.data.cnf.entity.CnfSmsProvider;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import cn.tolim.brainid.communal.data.cnf.service.CnfSmsProviderService;
import cn.tolim.brainid.communal.data.notification.NotificationDeliveryException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import cn.tolim.brainid.communal.data.jpa.query.LambdaQuery;
import org.apache.commons.lang3.StringUtils;

import java.util.concurrent.TimeUnit;

public class SmsOtpAuthnService {

    static final Cache<String, AbstractOtpAuthn> smsAuthnStore =
            Caffeine.newBuilder().expireAfterWrite(60, TimeUnit.MINUTES).build();

    CnfSmsProviderService smsProviderService;

    CnfEmailSendersService emailSendersService;

    RedisOtpTokenStore redisOptTokenStore;

    public SmsOtpAuthnService(CnfSmsProviderService smsProviderService, CnfEmailSendersService emailSendersService) {
        this.smsProviderService = smsProviderService;
        this.emailSendersService = emailSendersService;
    }

    public SmsOtpAuthnService(CnfSmsProviderService smsProviderService, CnfEmailSendersService emailSendersService, RedisOtpTokenStore redisOptTokenStore) {
        this.smsProviderService = smsProviderService;
        this.emailSendersService = emailSendersService;
        this.redisOptTokenStore = redisOptTokenStore;
    }

    public boolean isAvailable(String instId) {
        try {
            return getByInstId(instId) != null;
        } catch (NotificationDeliveryException exception) {
            return false;
        }
    }

    public AbstractOtpAuthn getByInstId(String instId) {
        AbstractOtpAuthn smsOtpAuthn = smsAuthnStore.getIfPresent(instId);
        if (smsOtpAuthn == null) {
            LambdaQuery<CnfSmsProvider> lambdaQuery = new LambdaQuery<CnfSmsProvider>();
            lambdaQuery.eq(CnfSmsProvider::getInstId, instId);
            CnfSmsProvider smsProvider = smsProviderService.get(lambdaQuery);
            if (smsProvider != null) {
                if ("aliyun".equalsIgnoreCase(smsProvider.getProvider())) {
                    smsOtpAuthn = new SmsOtpAuthnAliyun(
                            smsProvider.getAppKey(),
                            PasswordReciprocal.getInstance().decoder(smsProvider.getAppSecret()),
                            smsProvider.getTemplateId(),
                            smsProvider.getSignName());
                } else if ("tencentcloud".equalsIgnoreCase(smsProvider.getProvider())) {
                    smsOtpAuthn = new SmsOtpAuthnTencentCloud(
                            smsProvider.getAppKey(),
                            PasswordReciprocal.getInstance().decoder(smsProvider.getAppSecret()),
                            smsProvider.getSmsSdkAppId(),
                            smsProvider.getTemplateId(), smsProvider.getSignName());
                } else if ("neteasesms".equalsIgnoreCase(smsProvider.getProvider())) {
                    smsOtpAuthn = new SmsOtpAuthnYunxin(
                            smsProvider.getAppKey(),
                            PasswordReciprocal.getInstance().decoder(smsProvider.getAppSecret()),
                            smsProvider.getTemplateId());
                } else if ("email".equalsIgnoreCase(smsProvider.getProvider())) {
                    LambdaQuery<CnfEmailSenders> emailSenderslambdaQuery = new LambdaQuery<CnfEmailSenders>();
                    emailSenderslambdaQuery.eq(CnfEmailSenders::getInstId, instId);
                    CnfEmailSenders emailSender = emailSendersService.get(emailSenderslambdaQuery);
                    if (emailSender == null || StringUtils.isBlank(emailSender.getSmtpHost())) {
                        throw new NotificationDeliveryException("SMS_PROVIDER_UNAVAILABLE",
                                "The provider is configured for email but no email sender exists"
                                        + " for the institution");
                    }
                    String credentials = PasswordReciprocal.getInstance().decoder(emailSender.getCredentials());
                    EmailConfig emailConfig = new EmailConfig(
                            emailSender.getAccount(),
                            credentials,
                            emailSender.getSmtpHost(),
                            emailSender.getPort(),
                            ConstsBoolean.isTrue(emailSender.getSslSwitch()),
                            emailSender.getSender());
                    smsOtpAuthn = new MailOtpAuthn(emailConfig);
                } else {
                    throw new NotificationDeliveryException("SMS_PROVIDER_UNAVAILABLE",
                            "Unsupported SMS provider for the institution: "
                                    + smsProvider.getProvider());
                }

                if (redisOptTokenStore != null) {
                    smsOtpAuthn.setOptTokenStore(redisOptTokenStore);
                }
                smsAuthnStore.put(instId, smsOtpAuthn);
            }
        }
        return smsOtpAuthn;
    }

    public void setRedisOptTokenStore(RedisOtpTokenStore redisOptTokenStore) {
        this.redisOptTokenStore = redisOptTokenStore;
    }

}
