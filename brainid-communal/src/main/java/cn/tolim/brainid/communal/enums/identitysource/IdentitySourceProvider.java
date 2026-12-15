package cn.tolim.brainid.communal.enums.identitysource;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum IdentitySourceProvider implements BaseEnum {
  DINGTALK("dingtalk"),

  FEISHU("feishu");

  @JsonValue private final String code;

  IdentitySourceProvider(String code) {
    this.code = code;
  }

  @EnumConvert
  public static IdentitySourceProvider getType(String code) {
    IdentitySourceProvider[] values = values();
    for (IdentitySourceProvider value : values) {
      if (value.getCode().equals(code)) {
        return value;
      }
    }
    return null;
  }

  @Override
  public String getCode() {
    return code;
  }

  public String getName() {
    return Messages.get("display.identity_source_provider." + code + ".name");
  }

  @Override
  public String getDesc() {
    return Messages.get("display.identity_source_provider." + code + ".desc");
  }
}
