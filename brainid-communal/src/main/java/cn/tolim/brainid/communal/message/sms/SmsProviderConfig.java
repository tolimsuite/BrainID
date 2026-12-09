package cn.tolim.brainid.communal.message.sms;

import cn.tolim.brainid.communal.message.enums.SmsProvider;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;

public class SmsProviderConfig implements Serializable {

  @Serial private static final long serialVersionUID = 5611656522133230183L;

  @NotNull(message = "Platform type is required")
  private SmsProvider provider;

  public SmsProvider getProvider() {
    return provider;
  }

  public void setProvider(SmsProvider provider) {
    this.provider = provider;
  }

  public SmsProviderConfig() {}
}
