package cn.tolim.brainid.support.security.userdetails;

import cn.tolim.brainid.support.enums.BaseEnum;

public enum DataOrigin implements BaseEnum {
  INPUT("input", "Local"),

  DING_TALK("dingtalk", "DingTalk"),

  FEI_SHU("feishu", "Feishu");

  private final String code;

  private final String desc;

  DataOrigin(String code, String desc) {
    this.code = code;
    this.desc = desc;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return desc;
  }

  public String getType() {
    return code;
  }

  @Override
  public String toString() {
    return code;
  }
}
