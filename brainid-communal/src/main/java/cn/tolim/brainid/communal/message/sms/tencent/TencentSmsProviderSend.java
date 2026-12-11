package cn.tolim.brainid.communal.message.sms.tencent;

import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.sms.SendSmsRequest;
import cn.tolim.brainid.communal.message.sms.SmsProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsResponse;
import cn.tolim.brainid.support.i18n.Messages;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.sms.v20210111.SmsClient;
import com.tencentcloudapi.sms.v20210111.models.SendSmsResponse;
import com.tencentcloudapi.sms.v20210111.models.SendStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TencentSmsProviderSend implements SmsProviderSend {
  private final TencentSmsProviderConfig config;
  private final SmsClient client;

  public TencentSmsProviderSend(TencentSmsProviderConfig config) {
    this.config = config;

    Credential cred = new Credential(config.getSecretId(), config.getSecretKey());

    this.client = new SmsClient(cred, config.getRegion());
  }

  @Override
  public SmsResponse send(SendSmsRequest sendSmsParam) {
    try {

      com.tencentcloudapi.sms.v20210111.models.SendSmsRequest req =
          new com.tencentcloudapi.sms.v20210111.models.SendSmsRequest();

      req.setSmsSdkAppId(this.config.getSdkAppId());

      req.setSignName(this.config.getSignName());

      String templateId = sendSmsParam.getTemplate();
      req.setTemplateId(templateId);

      Map<String, String> parameters = sendSmsParam.getParameters();
      List<String> templateParamList = new ArrayList<>();
      parameters.forEach((key, value) -> templateParamList.add(value));
      req.setTemplateParamSet(templateParamList.toArray(new String[0]));

      String phone = sendSmsParam.getPhone();
      String[] phoneNumber = {phone.startsWith("+") ? phone : "+86" + phone};
      req.setPhoneNumberSet(phoneNumber);

      String sessionContext = "";
      req.setSessionContext(sessionContext);

      String extendCode = "";
      req.setExtendCode(extendCode);

      String senderid = "";
      req.setSenderId(senderid);

      SendSmsResponse res = client.SendSms(req);

      SendStatus sendStatus = res.getSendStatusSet()[0];
      log.info(SendSmsResponse.toJsonString(res));
      return new SmsResponse(
          sendStatus.getMessage(), "Ok".equals(sendStatus.getCode()), SmsProvider.TENCENT);
    } catch (TencentCloudSDKException e) {
      log.error(
          Messages.get(
              "log.communal.sms.tencent.send_failed", e.getErrorCode(), e.getMessage()));
      return new SmsResponse(e.getMessage(), Boolean.FALSE, SmsProvider.TENCENT);
    }
  }

  @Override
  public SmsProvider getProvider() {
    return SmsProvider.TENCENT;
  }
}
