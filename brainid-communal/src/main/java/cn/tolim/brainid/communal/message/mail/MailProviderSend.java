package cn.tolim.brainid.communal.message.mail;

import cn.tolim.brainid.communal.message.enums.MailProvider;

public interface MailProviderSend {

  void sendMail(SendMailRequest sendMailParam);

  void sendMailHtml(SendMailRequest sendMailParam);

  MailProvider getProvider();
}
