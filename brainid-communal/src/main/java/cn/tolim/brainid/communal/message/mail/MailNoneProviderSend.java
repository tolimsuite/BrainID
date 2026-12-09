package cn.tolim.brainid.communal.message.mail;

import cn.tolim.brainid.communal.message.enums.MailProvider;

public class MailNoneProviderSend implements MailProviderSend {

  @Override
  public void sendMail(SendMailRequest sendMailParam) {}

  @Override
  public void sendMailHtml(SendMailRequest sendMailParam) {}

  @Override
  public MailProvider getProvider() {
    return null;
  }
}
