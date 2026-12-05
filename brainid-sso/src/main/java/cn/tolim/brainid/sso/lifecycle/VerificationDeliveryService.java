package cn.tolim.brainid.sso.lifecycle;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.impl.MailOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;

@Service
public class VerificationDeliveryService {

    private final MailOtpAuthn mailOtpAuthn;
    private final SmsOtpAuthnService smsOtpAuthnService;

    public VerificationDeliveryService(MailOtpAuthn mailOtpAuthn,
                                       SmsOtpAuthnService smsOtpAuthnService) {
        this.mailOtpAuthn = mailOtpAuthn;
        this.smsOtpAuthnService = smsOtpAuthnService;
    }

    public void sendEmail(String recipientName, String email, String code) {
        UserInfo recipient = new UserInfo();
        recipient.setUsername(recipientName);
        recipient.setEmail(email);
        mailOtpAuthn.sendCode(recipient, code);
    }

    public void sendMobile(String instId, String mobile, String code) {
        AbstractOtpAuthn authn = smsOtpAuthnService.getByInstId(instId);
        UserInfo recipient = new UserInfo();
        recipient.setUsername(mobile);
        recipient.setMobile(mobile);
        if (!(authn instanceof SmsOtpAuthn smsAuthn) || !smsAuthn.sendCode(recipient, code)) {
            throw new ValidationException("SMS_PROVIDER_UNAVAILABLE",
                    "No SMS provider is configured to deliver the verification code");
        }
    }
}