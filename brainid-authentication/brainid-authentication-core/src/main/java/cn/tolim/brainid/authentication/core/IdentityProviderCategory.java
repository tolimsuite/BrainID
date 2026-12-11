package cn.tolim.brainid.authentication.core;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import java.util.List;

public enum IdentityProviderCategory implements BaseEnum {
  social("social", "Social", List.of()),

  enterprise(
      "enterprise",
      "Enterprise",
      List.of(IdentityProviderType.DINGTALK_OAUTH, IdentityProviderType.FEISHU_OAUTH));

  private final String code;

  private final String desc;

  private final List<IdentityProviderType> providers;

  IdentityProviderCategory(String code, String desc, List<IdentityProviderType> providers) {
    this.code = code;
    this.desc = desc;
    this.providers = providers;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return desc;
  }

  public List<IdentityProviderType> getProviders() {
    return providers;
  }

  @EnumConvert
  public static IdentityProviderCategory getType(String code) {
    IdentityProviderCategory[] values = values();
    for (IdentityProviderCategory status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new NullPointerException(Messages.get("error.authentication.idp.category_not_found"));
  }
}
