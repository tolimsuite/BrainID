package cn.tolim.brainid.core.message.sms;

import cn.tolim.brainid.communal.enums.SmsType;
import java.util.Map;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class SmsMsgEvent extends ApplicationEvent {

  private final SmsType type;

  private final Map<String, String> parameter;

  public SmsMsgEvent(SmsType type, Map<String, String> parameter) {
    super(parameter);
    this.type = type;
    this.parameter = parameter;
  }
}
