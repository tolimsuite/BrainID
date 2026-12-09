package cn.tolim.brainid.core.message.mail;

import cn.tolim.brainid.communal.enums.MailType;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class MailMessage implements Serializable {

  private MailType type;

  private String receiver;

  private Map<String, Object> parameter;

  public MailMessage(MailType type, String receiver, Map<String, Object> parameter) {
    this.type = type;
    this.receiver = receiver;
    this.parameter = parameter;
  }
}
