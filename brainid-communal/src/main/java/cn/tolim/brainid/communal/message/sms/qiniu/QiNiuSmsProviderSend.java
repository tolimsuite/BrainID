package cn.tolim.brainid.communal.message.sms.qiniu;

import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.sms.SendSmsRequest;
import cn.tolim.brainid.communal.message.sms.SmsProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsResponse;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import com.qiniu.common.QiniuException;
import com.qiniu.http.Response;
import com.qiniu.sms.SmsManager;
import com.qiniu.util.Auth;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;

public class QiNiuSmsProviderSend implements SmsProviderSend {
  private final SmsManager smsManager;

  public QiNiuSmsProviderSend(QiNiuSmsProviderConfig config) {
    Auth auth = Auth.create(config.getAccessKey(), config.getSecretKey());

    this.smsManager = new SmsManager(auth);
  }

  @Override
  public SmsResponse send(SendSmsRequest sendSmsParam) {
    try {
      Response resp =
          smsManager.sendSingleMessage(
              sendSmsParam.getTemplate(), sendSmsParam.getPhone(), sendSmsParam.getParameters());
      JsonNode response = JsonUtils.readTree(resp.bodyString());
      if (response != null
          && response.hasNonNull("message_id")
          && StringUtils.hasText(response.get("message_id").asString())) {
        return new SmsResponse("success", Boolean.TRUE, SmsProvider.QINIU);
      }
    } catch (QiniuException e) {
      log.error(Messages.get("log.communal.sms.qiniu.send_failed", e.getMessage()));
    }
    return new SmsResponse("failure", Boolean.FALSE, SmsProvider.QINIU);
  }

  @Override
  public SmsProvider getProvider() {
    return SmsProvider.QINIU;
  }
}
