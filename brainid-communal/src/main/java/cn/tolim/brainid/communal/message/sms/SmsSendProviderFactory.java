package cn.tolim.brainid.communal.message.sms;

import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.sms.aliyun.AliyunSmsProviderConfig;
import cn.tolim.brainid.communal.message.sms.aliyun.AliyunSmsProviderSend;
import cn.tolim.brainid.communal.message.sms.qiniu.QiNiuSmsProviderConfig;
import cn.tolim.brainid.communal.message.sms.qiniu.QiNiuSmsProviderSend;
import cn.tolim.brainid.communal.message.sms.tencent.TencentSmsProviderConfig;
import cn.tolim.brainid.communal.message.sms.tencent.TencentSmsProviderSend;
import cn.tolim.brainid.support.i18n.Messages;

public class SmsSendProviderFactory {

  private SmsSendProviderFactory() {}

  public static SmsProviderSend newInstance(SmsProviderConfig config) {
    SmsProvider provider = config.getProvider();

    if (SmsProvider.ALIYUN.equals(provider)) {
      return new AliyunSmsProviderSend((AliyunSmsProviderConfig) config);
    }

    if (SmsProvider.TENCENT.equals(provider)) {
      return new TencentSmsProviderSend((TencentSmsProviderConfig) config);
    }

    if (SmsProvider.QINIU.equals(provider)) {
      return new QiNiuSmsProviderSend((QiNiuSmsProviderConfig) config);
    }
    throw new IllegalArgumentException(Messages.get("error.communal.sms.provider_unsupported"));
  }
}
