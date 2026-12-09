package cn.tolim.brainid.communal.message.sms;

import cn.tolim.brainid.communal.message.enums.SmsProvider;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SmsResponse implements Serializable {

  private String message;

  private Boolean success;

  private SmsProvider provider;
}
