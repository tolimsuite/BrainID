package cn.tolim.brainid.communal.authentication.otp.notification;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsNotificationTemplate;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.query.LambdaQuery;
import cn.tolim.brainid.communal.data.notification.NotificationChannel;
import cn.tolim.brainid.communal.data.notification.NotificationDeliveryException;
import cn.tolim.brainid.communal.data.notification.NotificationSender;
import org.apache.commons.lang3.StringUtils;

public class SmsNotificationSender implements NotificationSender {

    private final SmsOtpAuthnService smsOtpAuthnService;
    private final UserInfoService userInfoService;
    private final String templateCode;
    private final String templateParam;

    public SmsNotificationSender(SmsOtpAuthnService smsOtpAuthnService,
                                 UserInfoService userInfoService, String templateCode,
                                 String templateParam) {
        this.smsOtpAuthnService = smsOtpAuthnService;
        this.userInfoService = userInfoService;
        this.templateCode = templateCode;
        this.templateParam = templateParam;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.SMS;
    }

    @Override
    public void send(String instId, String recipient, String subject, String body) {
        if (StringUtils.isBlank(templateCode) || StringUtils.isBlank(templateParam)) {
            throw new NotificationDeliveryException("SMS_TEMPLATE_REQUIRED",
                    "No notification SMS template is configured");
        }
        UserInfo user = recipient(instId, recipient);
        AbstractOtpAuthn provider = smsOtpAuthnService.getByInstId(instId);
        if (!(provider instanceof SmsOtpAuthn smsProvider)) {
            throw new NotificationDeliveryException("SMS_PROVIDER_UNAVAILABLE",
                    "No SMS provider is configured for the institution");
        }
        smsProvider.sendNotification(user, body, new SmsNotificationTemplate(templateCode,
                templateParam));
    }

    // The recipient is a mobile number, so the user row that owns it is the delivery target.
    private UserInfo recipient(String instId, String mobile) {
        if (StringUtils.isBlank(mobile)) {
            throw recipientNotFound();
        }
        UserInfo user = userInfoService.get(new LambdaQuery<UserInfo>()
                .eq(UserInfo::getMobile, mobile)
                .eq(UserInfo::getInstId, instId));
        if (user == null || StringUtils.isBlank(user.getMobile())) {
            throw recipientNotFound();
        }
        return user;
    }

    private static NotificationDeliveryException recipientNotFound() {
        return new NotificationDeliveryException("SMS_RECIPIENT_NOT_FOUND",
                "No user with that mobile number was found in the institution");
    }
}