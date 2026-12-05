package cn.tolim.brainid.communal.authentication.otp.sms;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.notification.NotificationDeliveryException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.sms.v20190711.SmsClient;
import com.tencentcloudapi.sms.v20190711.models.SendSmsRequest;
import com.tencentcloudapi.sms.v20190711.models.SendSmsResponse;
import com.tencentcloudapi.sms.v20190711.models.SendStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SmsOtpAuthnTencentCloud extends SmsOtpAuthn {
    private static final Logger logger = LoggerFactory.getLogger(SmsOtpAuthnTencentCloud.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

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
        String token = this.genToken(userInfo);
        boolean sent = sendCode(userInfo, token);
        if (sent) {
            this.optTokenStore.store(
                    userInfo,
                    token,
                    userInfo.getMobile(),
                    OtpTypes.SMS);
        }
        return sent;
    }

    @Override
    public boolean sendCode(UserInfo userInfo, String token) {
        String mobile = userInfo.getMobile();
        if (mobile != null && !"".equals(mobile)) {
            try {
                Credential cred = new Credential(secretId, secretKey);

                HttpProfile httpProfile = new HttpProfile();
                httpProfile.setEndpoint("sms.tencentcloudapi.com");

                ClientProfile clientProfile = new ClientProfile();
                clientProfile.setHttpProfile(httpProfile);

                SmsClient client = new SmsClient(cred, "ap-beijing", clientProfile);
                String params = "{\"PhoneNumberSet\":[\"" + mobile + "\"],"
                        + "\"TemplateID\":\"" + templateId + "\",\"Sign\":\"" + sign + "\","
                        + "\"TemplateParamSet\":[\"" + token + "\",\"" + this.interval + "\"],"
                        + "\"SmsSdkAppid\":\"" + smsSdkAppid + "\"}";

                SendSmsRequest req = SendSmsRequest.fromJsonString(params, SendSmsRequest.class);

                SendSmsResponse resp = client.SendSms(req);

                logger.debug("responseString " + SendSmsRequest.toJsonString(resp));
                if ("Ok".equalsIgnoreCase(resp.getSendStatusSet()[0].getCode())) {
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

    @Override
    public void sendNotification(UserInfo userInfo, String content, SmsNotificationTemplate template) {
        try {
            Credential cred = new Credential(secretId, secretKey);
            HttpProfile httpProfile = new HttpProfile();
            httpProfile.setEndpoint("sms.tencentcloudapi.com");
            ClientProfile clientProfile = new ClientProfile();
            clientProfile.setHttpProfile(httpProfile);
            SmsClient client = new SmsClient(cred, "ap-beijing", clientProfile);
            SendSmsRequest request = SendSmsRequest.fromJsonString(
                    notificationParams(userInfo.getMobile(), content, template.code()),
                    SendSmsRequest.class);
            SendSmsResponse response = client.SendSms(request);
            SendStatus[] statuses = response.getSendStatusSet();
            if (statuses == null || statuses.length == 0
                    || !"Ok".equalsIgnoreCase(statuses[0].getCode())) {
                throw new NotificationDeliveryException("NOTIFICATION_SEND_FAILED",
                        "Tencent Cloud rejected the SMS notification");
            }
        } catch (TencentCloudSDKException exception) {
            throw new NotificationDeliveryException("NOTIFICATION_SEND_FAILED",
                    "Tencent Cloud SMS notification failed", exception);
        }
    }

    // Tencent Cloud templates take positional parameters, so the template parameter name is unused.
    private String notificationParams(String mobile, String content, String code) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("PhoneNumberSet", List.of(mobile));
        params.put("TemplateID", code);
        params.put("Sign", sign);
        params.put("TemplateParamSet", List.of(content));
        params.put("SmsSdkAppid", smsSdkAppid);
        try {
            return MAPPER.writeValueAsString(params);
        } catch (JsonProcessingException exception) {
            throw new NotificationDeliveryException("NOTIFICATION_SEND_FAILED",
                    "SMS template parameters could not be serialized", exception);
        }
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
