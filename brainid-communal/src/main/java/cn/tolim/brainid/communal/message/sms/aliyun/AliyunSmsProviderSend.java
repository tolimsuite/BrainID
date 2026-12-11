package cn.tolim.brainid.communal.message.sms.aliyun;

import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.sms.SendSmsRequest;
import cn.tolim.brainid.communal.message.sms.SmsProviderSend;
import cn.tolim.brainid.communal.message.sms.SmsResponse;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import com.aliyun.dysmsapi20170525.Client;
import com.aliyun.dysmsapi20170525.models.SendSmsResponse;
import com.aliyun.tea.TeaException;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teautil.models.RuntimeOptions;

@SuppressWarnings("ALL")
public class AliyunSmsProviderSend implements SmsProviderSend {

  private final AliyunSmsProviderConfig config;
  private Client client;

  public AliyunSmsProviderSend(AliyunSmsProviderConfig config) {
    this.config = config;
    Config aliConfig = new Config();
    aliConfig.setAccessKeyId(config.getAccessKeyId());
    aliConfig.setAccessKeySecret(config.getAccessKeySecret());
    aliConfig.setEndpoint("dysmsapi.aliyuncs.com");
    try {
      this.client = new Client(aliConfig);
    } catch (Exception e) {
      log.error(Messages.get("log.communal.sms.aliyun.client_init_failed", e.getMessage()));
    }
  }

  @Override
  public SmsResponse send(SendSmsRequest sendSmsParam) {
    try {
      RuntimeOptions runtimeOptions = new RuntimeOptions();
      com.aliyun.dysmsapi20170525.models.SendSmsRequest request =
          new com.aliyun.dysmsapi20170525.models.SendSmsRequest()
              .setPhoneNumbers(sendSmsParam.getPhone())
              .setSignName(this.config.getSignName())
              .setTemplateCode(sendSmsParam.getTemplate())
              .setTemplateParam(JsonUtils.writeValueAsString(sendSmsParam.getParameters()));
      SendSmsResponse sendSmsResponse = this.client.sendSmsWithOptions(request, runtimeOptions);
      String code = sendSmsResponse.getBody().getCode();
      String message = sendSmsResponse.getBody().getMessage();
      return new SmsResponse(message, "OK".equals(code), SmsProvider.ALIYUN);
    } catch (TeaException error) {
      log.error(Messages.get("log.communal.sms.aliyun.send_failed", error.message));
      return new SmsResponse(error.message, Boolean.FALSE, SmsProvider.ALIYUN);
    } catch (Exception exception) {
      TeaException error = new TeaException(exception.getMessage(), exception);
      log.error(Messages.get("log.communal.sms.aliyun.send_failed", error.message));
      return new SmsResponse(error.message, Boolean.FALSE, SmsProvider.ALIYUN);
    }
  }

  @Override
  public SmsProvider getProvider() {
    return SmsProvider.ALIYUN;
  }
}
