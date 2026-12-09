package cn.tolim.brainid.communal.message.sms;

import cn.tolim.brainid.communal.message.enums.SmsProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public interface SmsProviderSend {

  Logger log = LoggerFactory.getLogger(SmsProviderSend.class);

  SmsResponse send(SendSmsRequest request);

  SmsProvider getProvider();
}
