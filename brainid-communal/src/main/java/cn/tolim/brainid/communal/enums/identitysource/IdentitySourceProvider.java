package cn.tolim.brainid.communal.enums.identitysource;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum IdentitySourceProvider implements BaseEnum {
  DINGTALK(
      "dingtalk",
      "DingTalk",
      "DingTalk is an enterprise collaboration platform built by Alibaba Group."),

  FEISHU(
      "feishu",
      "Feishu",
      "Feishu is a collaboration platform developed by ByteDance that integrates messaging,"
          + " calendars, documents, cloud storage, and workflows.");

  @JsonValue private final String code;
  private final String name;
  private final String desc;

  IdentitySourceProvider(String code, String name, String desc) {
    this.code = code;
    this.name = name;
    this.desc = desc;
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
    return name;
  }

  @Override
  public String getDesc() {
    return desc;
  }
}
