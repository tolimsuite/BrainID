package cn.tolim.brainid.communal.message.mail;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class SendMailRequest {

  private String sender;

  private String receiver;

  private String subject;

  private String body;
}
