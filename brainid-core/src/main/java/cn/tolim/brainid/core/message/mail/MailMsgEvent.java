package cn.tolim.brainid.core.message.mail;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MailType;
import java.util.Map;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class MailMsgEvent extends ApplicationEvent {

  private final MailType type;
  private final String receiver;
  private final Map<String, Object> parameter;
  private final Language language;

  public MailMsgEvent(MailType type, String receiver, Map<String, Object> parameter) {
    this(type, receiver, parameter, Language.ZH);
  }

  public MailMsgEvent(
      MailType type, String receiver, Map<String, Object> parameter, Language language) {
    super(type);
    this.type = type;
    this.receiver = receiver;
    this.parameter = parameter;
    this.language = language;
  }
}
