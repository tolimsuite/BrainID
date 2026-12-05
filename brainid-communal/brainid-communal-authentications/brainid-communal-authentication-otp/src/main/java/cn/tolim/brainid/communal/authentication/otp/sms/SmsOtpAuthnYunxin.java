package cn.tolim.brainid.communal.authentication.otp.sms;

import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.core.util.text.StringGenerator;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.http.HttpResponse;
import org.apache.http.NameValuePair;
import org.apache.http.client.HttpClient;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

// The Yunxin REST API only sends generated codes, so it inherits the unavailable notification path.
public class SmsOtpAuthnYunxin extends SmsOtpAuthn {
    private static final Logger logger = LoggerFactory.getLogger(SmsOtpAuthnYunxin.class);
    private static final String
            SERVER_URL = "https://api.netease.im/sms/sendcode.action";
    private String appKey;
    private String appSecret;
    private String templateId;

    public SmsOtpAuthnYunxin(String appKey, String appSecret, String templateId) {
        otpType = OtpTypes.SMS;
        this.appKey = appKey;
        this.appSecret = appSecret;
        this.templateId = templateId;
    }

    @Override
    public boolean produce(UserInfo userInfo) {
        HttpPost httpPost = null;
        String mobile = userInfo.getMobile();
        if (mobile != null && !"".equals(mobile)) {
            try {
                httpPost = new HttpPost(SERVER_URL);
                String curTime = String.valueOf((new Date()).getTime() / 1000L);
                String nonce = new StringGenerator(
                        StringGenerator.DEFAULT_CODE_NUMBER,
                        6
                ).randomGenerate();
                String checkSum = SmsOtpAuthnYunxinCheckSumBuilder
                        .getCheckSum(appSecret, nonce, curTime);
                httpPost.addHeader("AppKey", appKey);
                httpPost.addHeader("Nonce", nonce);
                httpPost.addHeader("CurTime", curTime);
                httpPost.addHeader("CheckSum", checkSum);
                httpPost.addHeader("Content-Type",
                        "application/x-www-form-urlencoded;charset=utf-8");

                List<NameValuePair> nvps = new ArrayList<NameValuePair>();
                nvps.add(new BasicNameValuePair("templateid", templateId));
                nvps.add(new BasicNameValuePair("mobile", userInfo.getMobile()));
                nvps.add(new BasicNameValuePair("codeLen", digits + ""));

                httpPost.setEntity(new UrlEncodedFormEntity(nvps, "utf-8"));
                HttpClient httpClient = HttpClientBuilder.create().build();
                HttpResponse response = httpClient.execute(httpPost);
                String responseString = EntityUtils.toString(response.getEntity(), "utf-8");
                YunxinSms yunxinSms =
                        JsonUtils.stringToObject(responseString, YunxinSms.class);
                nonce = yunxinSms.getObj() == null ? nonce : yunxinSms.getObj();
                this.optTokenStore.store(
                        userInfo,
                        nonce,
                        userInfo.getMobile(),
                        OtpTypes.SMS);
                return true;
            } catch (Exception e) {
                logger.error("Unable to produce SMS OTP for user {}", userInfo.getUsername(), e);
                throw new IllegalStateException(
                        "Unable to produce SMS OTP for user " + userInfo.getUsername(), e);
            } finally {
                if (httpPost != null) {
                    httpPost.releaseConnection();
                }
            }
        }
        return false;
    }

    @Override
    public boolean validate(UserInfo userInfo, String token) {
        return this.optTokenStore.validate(userInfo, token, OtpTypes.SMS, interval);
    }

    public String getAppKey() {
        return appKey;
    }

    public void setAppKey(String appKey) {
        this.appKey = appKey;
    }

    public String getAppSecret() {
        return appSecret;
    }

    public void setAppSecret(String appSecret) {
        this.appSecret = appSecret;
    }

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public class YunxinSms {
        int code;
        String msg;
        String obj;

        public YunxinSms() {
        }

        public int getCode() {
            return code;
        }

        public void setCode(int code) {
            this.code = code;
        }

        public String getMsg() {
            return msg;
        }

        public void setMsg(String msg) {
            this.msg = msg;
        }

        public String getObj() {
            return obj;
        }

        public void setObj(String obj) {
            this.obj = obj;
        }

    }

}

class SmsOtpAuthnYunxinCheckSumBuilder {
    private static final char[] HEX_DIGITS = {'0', '1', '2', '3', '4', '5',
            '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};

    public static String getCheckSum(String appSecret, String nonce, String curTime) {
        return encode("sha1", appSecret + nonce + curTime);
    }

    private static String encode(String algorithm, String value) {
        if (value == null) {
            throw new IllegalArgumentException("Value must not be null");
        }
        try {
            MessageDigest messageDigest
                    = MessageDigest.getInstance(algorithm);
            messageDigest.update(value.getBytes());
            return getFormattedText(messageDigest.digest());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String getFormattedText(byte[] bytes) {
        int len = bytes.length;
        StringBuilder buf = new StringBuilder(len * 2);
        for (int j = 0; j < len; j++) {
            buf.append(HEX_DIGITS[(bytes[j] >> 4) & 0x0f]);
            buf.append(HEX_DIGITS[bytes[j] & 0x0f]);
        }
        return buf.toString();
    }
}
