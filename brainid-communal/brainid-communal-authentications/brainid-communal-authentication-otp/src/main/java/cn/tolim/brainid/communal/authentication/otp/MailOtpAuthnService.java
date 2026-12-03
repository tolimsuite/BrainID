package cn.tolim.brainid.communal.authentication.otp;

import cn.tolim.brainid.communal.authentication.otp.impl.MailOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.token.RedisOtpTokenStore;
import cn.tolim.brainid.communal.core.config.EmailConfig;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.cnf.entity.CnfEmailSenders;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.sql.Types;
import java.util.concurrent.TimeUnit;

public class MailOtpAuthnService {

    protected static final Cache<String, AbstractOtpAuthn> otpAuthnStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(60, TimeUnit.MINUTES)
                    .build();

    CnfEmailSendersService emailSendersService;

    RedisOtpTokenStore redisOptTokenStore;

    public MailOtpAuthnService(CnfEmailSendersService emailSendersService) {
        this.emailSendersService = emailSendersService;
    }

    public MailOtpAuthnService(RedisOtpTokenStore redisOptTokenStore) {
        this.redisOptTokenStore = redisOptTokenStore;
    }

    public AbstractOtpAuthn getMailOtpAuthn(String instId) {
        AbstractOtpAuthn otpAuthn = otpAuthnStore.getIfPresent(instId);
        if (otpAuthn == null) {
            CnfEmailSenders emailSender =
                    emailSendersService.findOne("where instid = ? ", new Object[]{instId}, new int[]{Types.VARCHAR});

            String credentials = PasswordReciprocal.getInstance().decoder(emailSender.getCredentials());
            EmailConfig emailConfig =
                    new EmailConfig(
                            emailSender.getAccount(),
                            credentials,
                            emailSender.getSmtpHost(),
                            emailSender.getPort(),
                            ConstsBoolean.isTrue(emailSender.getSslSwitch()),
                            emailSender.getSender());
            MailOtpAuthn mailOtpAuthn = new MailOtpAuthn(emailConfig);
            mailOtpAuthn.setInterval(60 * 5);
            if (redisOptTokenStore != null) {
                mailOtpAuthn.setOptTokenStore(redisOptTokenStore);
            }
            otpAuthn = mailOtpAuthn;
        }
        otpAuthnStore.put(instId, otpAuthn);
        return otpAuthn;
    }

    public void setRedisOptTokenStore(RedisOtpTokenStore redisOptTokenStore) {
        this.redisOptTokenStore = redisOptTokenStore;
    }

}
