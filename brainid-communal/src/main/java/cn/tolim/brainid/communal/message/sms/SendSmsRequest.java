package cn.tolim.brainid.communal.message.sms;

import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
public class SendSmsRequest implements Serializable {

  private String phone;

  private String template;

  private Map<String, String> parameters;
}
