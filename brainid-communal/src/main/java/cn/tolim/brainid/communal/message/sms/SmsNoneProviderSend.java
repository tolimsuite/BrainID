package cn.tolim.brainid.communal.message.sms;

import cn.tolim.brainid.communal.message.enums.SmsProvider;

public class SmsNoneProviderSend implements SmsProviderSend {
  @Override
  public SmsResponse send(SendSmsRequest request) {
    return null;
  }

  @Override
  public SmsProvider getProvider() {
    return null;
  }
}
