package cn.tolim.brainid.communal.authentication.otp.sms;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.sms.v20190711.SmsClient;
import com.tencentcloudapi.sms.v20190711.models.SendSmsRequest;
import com.tencentcloudapi.sms.v20190711.models.SendSmsResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SmsOtpAuthnTencentCloud extends SmsOtpAuthn {
    private static final Logger logger = LoggerFactory.getLogger(SmsOtpAuthnTencentCloud.class);

    String secretId;
    String secretKey;
    String smsSdkAppid;
    String templateId;
    String sign;

    public SmsOtpAuthnTencentCloud() {
        otpType = OtpTypes.SMS;
    }

    public SmsOtpAuthnTencentCloud(String secretId, String secretKey, String smsSdkAppid, String templateId,
                                   String sign) {
        otpType = OtpTypes.SMS;
        this.secretId = secretId;
        this.secretKey = secretKey;
        this.smsSdkAppid = smsSdkAppid;
        this.templateId = templateId;
        this.sign = sign;
    }

    @Override
    public boolean produce(UserInfo userInfo) {
        String mobile = userInfo.getMobile();
        if (mobile != null && !"".equals(mobile)) {
            try {
                Credential cred = new Credential(secretId, secretKey);

                HttpProfile httpProfile = new HttpProfile();
                httpProfile.setEndpoint("sms.tencentcloudapi.com");

                ClientProfile clientProfile = new ClientProfile();
                clientProfile.setHttpProfile(httpProfile);

                SmsClient client = new SmsClient(cred, "ap-beijing", clientProfile);
                String token = this.genToken(userInfo);
                String params = "{\"PhoneNumberSet\":[\"" + mobile + "\"],"
                        + "\"TemplateID\":\"" + templateId + "\",\"Sign\":\"" + sign + "\","
                        + "\"TemplateParamSet\":[\"" + token + "\",\"" + this.interval + "\"],"
                        + "\"SmsSdkAppid\":\"" + smsSdkAppid + "\"}";

                SendSmsRequest req = SendSmsRequest.fromJsonString(params, SendSmsRequest.class);

                SendSmsResponse resp = client.SendSms(req);

                logger.debug("responseString " + SendSmsRequest.toJsonString(resp));
                if ("Ok".equalsIgnoreCase(resp.getSendStatusSet()[0].getCode())) {
                    this.optTokenStore.store(
                            userInfo,
                            token,
                            userInfo.getMobile(),
                            OtpTypes.SMS);
                    return true;
                }

            } catch (Exception e) {
                logger.error(" produce code error ", e);
            }
        }
        return false;
    }

    @Override
    public boolean validate(UserInfo userInfo, String token) {
        return this.optTokenStore.validate(userInfo, token, OtpTypes.SMS, interval);
    }

    public String getSecretId() {
        return secretId;
    }

    public void setSecretId(String secretId) {
        this.secretId = secretId;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getSmsSdkAppid() {
        return smsSdkAppid;
    }

    public void setSmsSdkAppid(String smsSdkAppid) {
        this.smsSdkAppid = smsSdkAppid;
    }

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getSign() {
        return sign;
    }

    public void setSign(String sign) {
        this.sign = sign;
    }

}
