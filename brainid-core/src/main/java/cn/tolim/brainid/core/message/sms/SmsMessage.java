package cn.tolim.brainid.core.message.sms;

import cn.tolim.brainid.communal.enums.SmsType;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class SmsMessage implements Serializable {

  private SmsType type;

  private Map<String, String> parameter;

  public SmsMessage(SmsType type, Map<String, String> parameter) {
    this.type = type;
    this.parameter = parameter;
  }
}
